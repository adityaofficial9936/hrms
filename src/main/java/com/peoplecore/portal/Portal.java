package com.peoplecore.portal;

import static org.springframework.http.HttpStatus.FORBIDDEN;

import com.peoplecore.identity.Access;
import com.peoplecore.organization.Organization;
import com.peoplecore.workflow.Notifications;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
class Portal {

  private final Access access;
  private final Organization org;
  private final Notifications notices;
  private final JdbcTemplate db;

  Portal(
    Access access,
    Organization org,
    Notifications notices,
    JdbcTemplate db
  ) {
    this.access = access;
    this.org = org;
    this.notices = notices;
    this.db = db;
  }

  JdbcTemplate jdbc() {
    return db;
  }

  void log(String event) {
    access.log(event);
  }

  long actor() {
    return access.id();
  }

  void inform(long recipient, String key, String message) {
    notices.notifyUser(recipient, key, message);
  }

  long write() {
    long id = access.id();
    org.lock();
    return id;
  }

  boolean exists(String sql, Object... args) {
    return db.queryForObject("select exists(" + sql + ")", Boolean.class, args);
  }

  boolean allowed(long id, String grant, String... roles) {
    return (
      (!access.shared() || access.grant().permissions().contains(grant)) &&
      List.of(roles).contains(
        db.queryForObject(
          "select access_role from employees where active and id=?",
          String.class,
          id
        )
      )
    );
  }

  void allow(boolean ok) {
    if (!ok) throw new ResponseStatusException(FORBIDDEN);
  }

  LocalDate today() {
    return LocalDate.now(ZoneId.of(org.settings().zone()));
  }

  List<Map<String, Object>> directory() {
    return db.queryForList(
      "select id,name,title,department from employees where active order by name,id"
    );
  }

  Map<String, Object> personal() {
    long actor = access.id();
    return Map.of(
      "today",
      today(),
      "directory",
      directory(),
      "attendance",
      db.queryForList(
        "select work_day,arrival,departure from attendance where employee=? order by work_day desc limit 7",
        actor
      ),
      "leave",
      db.queryForList(
        "select starts,ends,status from leaves where employee=? and ends>=? and status in ('Pending','Approved') order by starts",
        actor,
        today()
      ),
      "assets",
      db.queryForObject(
        "select count(*) from assets where holder=?",
        Integer.class,
        actor
      ),
      "training",
      db.queryForObject(
        "select count(*) from enrollments where learner=? and completed is null",
        Integer.class,
        actor
      ),
      "notices",
      db.queryForList(
        "select title,body,event_day from community_posts where kind='Announcement' or (kind='Event' and event_day>=?) order by created desc limit 4",
        today()
      )
    );
  }

  private static final String TEAM = """
  join employees m on m.id=e.manager_id and m.department=e.department
  where e.active and m.active and m.access_role='MANAGER' and m.id=?
  """;

  Map<String, Object> team() {
    long actor = access.id();
    allow(allowed(actor, "team.read", "MANAGER"));
    LocalDate day = today();
    return Map.of(
      "today",
      day,
      "members",
      db.queryForList(
        """
        select e.id,e.name,e.title,a.arrival,a.departure,
        (select count(*) from work_entries w where w.employee=e.id and w.state='Submitted') as timesheets,
        (select count(*) from claims c where c.employee=e.id and c.state='Submitted') as expenses
        from employees e left join attendance a on a.employee=e.id and a.work_day=?
        """ +
          TEAM +
          " order by e.name",
        day,
        actor
      ),
      "leave",
      db.queryForList(
        "select e.name,l.starts,l.ends,l.status from leaves l join employees e on e.id=l.employee " +
          TEAM +
          " and l.ends>=? and l.status in ('Approved','Pending') order by l.starts",
        actor,
        day
      )
    );
  }
}
