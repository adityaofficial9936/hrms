package com.peoplecore.workflow;

import com.peoplecore.identity.CompanyScope;
import java.time.*;
import java.util.*;
import java.util.function.Supplier;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
@EnableScheduling
public class DeliveryWorker {

  private final JdbcTemplate db;
  private final TransactionTemplate tx;
  private final CompanyScope scope;
  private final Notifications alerts;
  private final ObjectProvider<JavaMailSender> mail;
  private final String sender;
  private final boolean shared;
  private final boolean enabled;

  DeliveryWorker(
    JdbcTemplate db,
    TransactionTemplate tx,
    CompanyScope scope,
    Notifications alerts,
    ObjectProvider<JavaMailSender> mail,
    @Value("${SMTP_FROM:${spring.mail.username:}}") String sender,
    org.springframework.core.env.Environment env,
    @Value("${peoplecore.alert-mail:false}") boolean enabled
  ) {
    this.db = db;
    this.tx = tx;
    this.scope = scope;
    this.alerts = alerts;
    this.mail = mail;
    this.sender = sender;
    this.shared = env.matchesProfiles("shared");
    this.enabled = enabled;
  }

  private <T> T scoped(String slug, Supplier<T> work) {
    return tx.execute(status -> {
      if (shared) scope.publicCompany(slug);
      return work.get();
    });
  }

  @Scheduled(
    initialDelayString = "${peoplecore.worker-delay:30000}",
    fixedDelay = 30000
  )
  public void tick() {
    for (String slug : shared
      ? db.queryForList("select slug from companies where active", String.class)
      : List.of("")) {
      try {
        scoped(slug, () -> {
          remind();
          milestones();
          return true;
        });
        if (enabled) for (int i = 0; i < 25; i++) {
          var job = scoped(slug, this::claim);
          if (job == null) break;
          String outcome = send(job);
          scoped(slug, () -> {
            finish(job, outcome);
            return true;
          });
        }
      } catch (RuntimeException failure) {
        org.slf4j.LoggerFactory.getLogger(DeliveryWorker.class).warn(
          "Notification worker interrupted for one workspace ({})",
          failure.getClass().getSimpleName()
        );
      }
    }
  }

  private void milestones() {
    var soon = LocalDate.now().plusDays(14);
    for (var row : db.queryForList(
      "select id,employee from private_documents where state='Approved' and employee is not null and not reminded and expires<=? order by expires limit 100 for update",
      soon
    )) {
      if (
        db.update(
          "update private_documents set reminded=true where id=? and not reminded",
          row.get("id")
        ) == 1
      ) alerts.notifyUser(
        (long) row.get("employee"),
        "expiry:" + row.get("id"),
        "Check the expiry date of a document in your library."
      );
    }
    for (var row : db.queryForList(
      """
      select p.id,a.employee_id,e.probation_end from joining_plans p join applications a on a.id=p.applicant
      join employees e on e.id=a.employee_id where not p.reminded and e.active and e.probation_end<=? order by e.probation_end limit 100
      """,
      soon
    )) {
      if (
        db.update(
          "update joining_plans set reminded=true where id=? and not reminded",
          row.get("id")
        ) == 1
      ) {
        for (long officer : db.queryForList(
          "select id from employees where active and access_role in ('ADMIN','HR')",
          Long.class
        ))
          alerts.notifyUser(
            officer,
            "probation:" + row.get("id"),
            "Review probation for employee #" +
              row.get("employee_id") +
              " by " +
              row.get("probation_end") +
              "."
          );
      }
    }
  }

  private void remind() {
    var now = OffsetDateTime.now();
    var ids = db.queryForList(
      """
      select distinct request_id from flow_tasks where state='Pending' and
      ((not reminded and due<=?) or (not escalated and due<=?)) order by request_id limit 100
      """,
      UUID.class,
      now.plusMinutes(30),
      now
    );
    for (UUID id : ids) {
      if (
        db
          .queryForList(
            "select id from flow_requests where id=? and state='Pending' for update",
            id
          )
          .isEmpty()
      ) continue;
      for (var task : db.queryForList(
        """
        select id,case when expires>current_timestamp then substitute else assignee end as recipient,
        due<=? as late from flow_tasks where request_id=? and state='Pending'
        and ((not reminded and due<=?) or (not escalated and due<=?))
        """,
        now,
        id,
        now.plusMinutes(30),
        now
      )) {
        boolean late = (boolean) task.get("late");
        Object taskId = task.get("id");
        alerts.notifyUser(
          (long) task.get("recipient"),
          (late ? "late:" : "remind:") + taskId,
          late ? "A review is overdue." : "A review is due within 30 minutes."
        );
        if (late) {
          for (long admin : db.queryForList(
            "select id from employees where access_role='ADMIN' and active and id<>?",
            Long.class,
            task.get("recipient")
          ))
            alerts.notifyUser(
              admin,
              "escalation:" + taskId,
              "An approval deadline was missed. Contact reviewer #" +
                task.get("recipient") +
                "."
            );
          db.update(
            "insert into flow_events(request_id,action_name,note) values(?,'Deadline missed','Overdue review escalated')",
            id
          );
        }
        db.update(
          "update flow_tasks set reminded=true,escalated=? where id=?",
          late,
          taskId
        );
      }
    }
  }

  record Job(UUID id, String email, int attempt, boolean eligible) {}

  private Job claim() {
    // Expired leases have an unknown SMTP outcome. Do not automatically resend.
    db.update(
      "update notices set delivery='Review' where delivery='Sending' and next_attempt<=current_timestamp"
    );
    var jobs = db.query(
      """
      select n.id,e.email,n.attempts,e.active and e.alert_email as eligible from notices n join employees e on e.id=n.recipient
      where n.delivery='Queued' and n.next_attempt<=current_timestamp order by n.next_attempt,n.id limit 1 for update skip locked
      """,
      (rs, i) ->
        new Job(
          rs.getObject(1, UUID.class),
          rs.getString(2),
          rs.getInt(3) + 1,
          rs.getBoolean(4)
        )
    );
    if (jobs.isEmpty()) return null;
    var job = jobs.getFirst();
    db.update(
      "update notices set delivery='Sending',attempts=?,next_attempt=? where id=?",
      job.attempt,
      OffsetDateTime.now().plusMinutes(5),
      job.id
    );
    return job;
  }

  private String send(Job job) {
    if (!job.eligible) return "Skipped";
    try {
      var provider = mail.getIfAvailable();
      if (provider == null || sender.isBlank()) return "Unavailable";
      var message = new SimpleMailMessage();
      message.setFrom(sender);
      message.setTo(job.email);
      message.setSubject("PeopleCore notification");
      message.setText(
        "You have a new notification. Sign in to PeopleCore to view it."
      );
      provider.send(message);
      return "Sent";
    } catch (MailAuthenticationException ex) {
      return "Unavailable";
    } catch (RuntimeException ex) {
      return "Review";
    }
  }

  private void finish(Job job, String outcome) {
    String state = outcome.equals("Unavailable")
      ? job.attempt >= 4
        ? "Failed"
        : "Queued"
      : outcome;
    db.update(
      "insert into notice_attempts(notice_id,attempt,outcome) values(?,?,?)",
      job.id,
      job.attempt,
      outcome
    );
    db.update(
      "update notices set delivery=?,next_attempt=? where id=? and delivery='Sending' and attempts=?",
      state,
      OffsetDateTime.now().plusMinutes(1L << job.attempt),
      job.id,
      job.attempt
    );
  }
}
