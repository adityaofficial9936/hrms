package com.peoplecore.portal;

import static com.peoplecore.identity.Access.require;

import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class Helpdesk {

  private final Portal p;
  private final JdbcTemplate db;

  Helpdesk(Portal p) {
    this.p = p;
    db = p.jdbc();
  }

  enum Category {
    Benefits,
    Payroll,
    Leave,
    Documents,
    Grievance,
    Hiring,
    Transfer,
    General,
  }

  enum Priority {
    Normal,
    High,
    Urgent,
  }

  enum Action {
    Reply,
    Internal,
    Resolve,
    Escalate,
    Rate,
  }

  record Ticket(
    @NotNull UUID id,
    @NotNull Category category,
    @NotNull Priority priority,
    @Positive long officer,
    @NotBlank @Size(max = 120) String subject,
    @NotBlank @Size(max = 2000) String message,
    UUID attachment
  ) {}

  record Update(
    @NotNull UUID id,
    @NotNull Action action,
    @Positive int revision,
    @Size(max = 2000) String message,
    @Min(1) @Max(5) Integer rating
  ) {}

  private boolean handler(long actor) {
    return p.allowed(actor, "support.handle", "HR");
  }

  private static final String VISIBLE =
    " (c.reporter=? or (c.officer=? and ?)) ";

  Map<String, Object> board() {
    long actor = p.actor();
    boolean officer = handler(actor);
    return Map.of(
      "cases",
      db.queryForList(
        """
        select c.id,c.subject,c.category,c.priority,c.reporter,c.officer,c.created,c.due,c.escalated,c.resolved,c.revision,c.rating,
        c.attachment,r.name as requester,h.name as handler from support_cases c join employees r on r.id=c.reporter
        join employees h on h.id=c.officer where
        """ +
          VISIBLE +
          " order by c.created desc",
        actor,
        actor,
        officer
      ),
      "messages",
      db.queryForList(
        """
        select m.id,m.ticket,m.kind,m.message,m.created,e.name from case_messages m join employees e on e.id=m.author
        join support_cases c on c.id=m.ticket where
        """ +
          VISIBLE +
          " and (m.kind<>'Internal' or (c.officer=? and ?)) order by m.created",
        actor,
        actor,
        officer,
        actor,
        officer
      ),
      "officers",
      db.queryForList(
        "select id,name,department from employees where active and access_role='HR' and id<>? order by name",
        actor
      ),
      "documents",
      db.queryForList(
        "select id,title,revision from private_documents where employee=? and category='Personal' and state='Approved' and (expires is null or expires>=?) order by created desc",
        actor,
        p.today()
      )
    );
  }

  private void message(
    UUID id,
    UUID ticket,
    long actor,
    String kind,
    String body
  ) {
    db.update(
      "insert into case_messages(id,ticket,author,kind,message) values(?,?,?,?,?)",
      id,
      ticket,
      actor,
      kind,
      body.strip()
    );
  }

  private void notify(long recipient, UUID event) {
    p.inform(
      recipient,
      "support:" + event,
      "A private request has been updated. Open Helpdesk to review it."
    );
  }

  UUID open(Ticket t) {
    long actor = p.write();
    p.allow(
      actor != t.officer &&
        p.exists(
          "select 1 from employees where id=? and active and access_role='HR'",
          t.officer
        )
    );
    if (t.attachment != null) {
      p.allow(
        t.category != Category.Grievance &&
          p.exists(
            "select 1 from private_documents where employee=? and id=? and category='Personal' and state='Approved' and (expires is null or expires>=?)",
            actor,
            t.attachment,
            p.today()
          )
      );
    }
    if (
      p.exists(
        "select 1 from support_cases c join case_messages m on m.ticket=c.id where c.id=? and c.reporter=? and c.officer=? and c.subject=? and c.category=? and c.priority=? and c.attachment is not distinct from ? and m.kind='Open' and m.message=?",
        t.id,
        actor,
        t.officer,
        t.subject.strip(),
        t.category.name(),
        t.priority.name(),
        t.attachment,
        t.message.strip()
      )
    ) return t.id;
    int hours = switch (t.priority) {
      case Normal -> 72;
      case High -> 24;
      case Urgent -> 4;
    };
    db.update(
      "insert into support_cases(id,reporter,officer,category,priority,subject,attachment,due) values(?,?,?,?,?,?,?,?)",
      t.id,
      actor,
      t.officer,
      t.category.name(),
      t.priority.name(),
      t.subject.strip(),
      t.attachment,
      OffsetDateTime.now().plusHours(hours)
    );
    message(UUID.randomUUID(), t.id, actor, "Open", t.message);
    notify(t.officer, t.id);
    p.log("Private request created");
    return t.id;
  }

  void update(UUID ticket, Update u) {
    long actor = p.write();
    var rows = db.queryForList(
      "select c.reporter,c.officer,c.revision,c.resolved,c.rating,c.escalated from support_cases c where c.id=? and " +
        VISIBLE +
        " for update",
      ticket,
      actor,
      actor,
      handler(actor)
    );
    p.allow(!rows.isEmpty());
    var c = rows.getFirst();
    long reporter = (long) c.get("reporter"),
      officer = (long) c.get("officer");
    boolean staff = actor == officer;
    switch (u.action) {
      case Resolve, Internal -> p.allow(staff);
      case Rate, Escalate -> p.allow(!staff);
      default -> {
      }
    }
    require(
      (int) c.get("revision") == u.revision,
      "Request changed. Refresh to continue."
    );
    if (u.action == Action.Rate) {
      require(
        c.get("resolved") != null &&
          c.get("rating") == null &&
          u.rating != null,
        "Rate a resolved request once"
      );
      db.update(
        "update support_cases set rating=?,revision=revision+1 where id=?",
        u.rating,
        ticket
      );
    } else {
      require(c.get("resolved") == null, "Request is resolved");
      require(u.message != null && !u.message.isBlank(), "Enter a message");
      message(u.id, ticket, actor, u.action.name(), u.message);
      if (u.action == Action.Internal) return;
      if (u.action == Action.Escalate) {
        require(!((boolean) c.get("escalated")), "Already escalated");
        db.update("update support_cases set escalated=true where id=?", ticket);
      }
      if (u.action == Action.Resolve) db.update(
        "update support_cases set resolved=current_timestamp where id=?",
        ticket
      );
      db.update(
        "update support_cases set revision=revision+1 where id=?",
        ticket
      );
      notify(staff ? reporter : officer, u.id);
    }
    p.log("Private request updated");
  }
}
