package com.peoplecore.workflow;

import static com.peoplecore.identity.Access.require;

import com.peoplecore.identity.Access;
import com.peoplecore.organization.Organization;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@Transactional
public class Notifications {

  final JdbcTemplate db;
  final Access access;
  final Organization org;
  final boolean enabled;

  Notifications(
    JdbcTemplate db,
    Access access,
    Organization org,
    @Value("${peoplecore.alert-mail:false}") boolean enabled
  ) {
    this.db = db;
    this.access = access;
    this.org = org;
    this.enabled = enabled;
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public void notifyUser(long recipient, String key, String message) {
    enqueue(recipient, key, message, OffsetDateTime.now());
  }

  private void enqueue(
    long recipient,
    String key,
    String message,
    OffsetDateTime at
  ) {
    db.update(
      """
      insert into notices(id,recipient,event_key,message,available,next_attempt,delivery)
      select ?,id,?,?,?,?,case when alert_email and ? then 'Queued' else 'In-app' end
      from employees where id=? and active
      """,
      UUID.randomUUID(),
      key,
      message,
      at,
      at,
      enabled,
      recipient
    );
  }

  void announce(UUID id, String text, OffsetDateTime scheduled) {
    OffsetDateTime at = scheduled == null ? OffsetDateTime.now() : scheduled;
    long me = access.id();
    org.lock();
    require(
      at.isBefore(OffsetDateTime.now().plusYears(1)),
      "Choose a date within one year"
    );
    String prefix = "bulletin:" + me + ":" + id + ":";
    String key =
      prefix + (scheduled == null ? "now" : scheduled.toInstant().toString());
    var existing = db.queryForList(
      "select event_key,message from notices where recipient=? and event_key like ?",
      me,
      prefix + "%"
    );
    if (!existing.isEmpty()) {
      var previous = existing.getFirst();
      require(
        key.equals(previous.get("event_key")) &&
          text.equals(previous.get("message")),
        "Announcement key already used"
      );
      return;
    }
    for (long recipient : db.queryForList(
      "select id from employees where active",
      Long.class
    ))
      enqueue(recipient, key, text, at);
    access.log("Scheduled announcement " + id);
  }

  Map<String, Long> unread() {
    return Map.of("unread", count(access.id()));
  }

  private long count(long me) {
    return db.queryForObject(
      "select count(*) from notices where recipient=? and available<=current_timestamp and not seen",
      Long.class,
      me
    );
  }

  Map<String, Object> inbox() {
    long me = access.id();
    return Map.of(
      "items",
      db.queryForList(
        "select id,message,available,seen,delivery from notices where recipient=? and available<=current_timestamp order by seen,available desc,id limit 100",
        me
      ),
      "enabled",
      enabled,
      "email",
      db.queryForObject(
        "select alert_email from employees where id=?",
        Boolean.class,
        me
      ),
      "unread",
      count(me)
    );
  }

  void read(UUID id) {
    require(
      db.update(
        "update notices set seen=true where id=? and recipient=? and available<=current_timestamp",
        id,
        access.id()
      ) == 1,
      "Notification unavailable"
    );
  }

  void preference(boolean email) {
    require(!email || enabled, "Email alerts are disabled");
    db.update(
      "update employees set alert_email=? where id=?",
      email,
      access.id()
    );
  }

  List<Map<String, Object>> deliveries() {
    access.id();
    return db.queryForList(
      """
      select n.id,n.delivery,n.attempts,n.available,a.attempt,a.outcome,a.created from notices n
      left join notice_attempts a on n.id=a.notice_id where n.delivery<>'In-app'
      order by n.available desc,n.id,a.attempt desc limit 100
      """
    );
  }
}
