package com.peoplecore.operations;

import static org.springframework.http.HttpStatus.FORBIDDEN;

import com.peoplecore.identity.Access;
import com.peoplecore.organization.Organization;
import com.peoplecore.workflow.Notifications;
import java.time.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
class Operations {

  final Access access;
  final Organization org;
  final Notifications notices;
  final JdbcTemplate db;

  Operations(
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

  boolean exists(String sql, Object... args) {
    return db.queryForObject("select exists(" + sql + ")", Boolean.class, args);
  }

  LocalDate today() {
    return LocalDate.now(ZoneId.of(org.settings().zone()));
  }

  boolean permission(String name) {
    return !access.shared() || access.grant().permissions().contains(name);
  }

  boolean staff(long id, String grant) {
    return (
      permission(grant) &&
      exists(
        "select 1 from employees where id=? and active and access_role in ('ADMIN','HR')",
        id
      )
    );
  }

  long write(String grant) {
    long actor = access.id();
    if (
      grant != null && !staff(actor, grant)
    ) throw new ResponseStatusException(FORBIDDEN);
    org.lock();
    return actor;
  }

  void allow(boolean allowed) {
    if (!allowed) throw new ResponseStatusException(FORBIDDEN);
  }

  boolean finance(long id) {
    return (
      permission("expenses.finance") &&
      exists(
        "select 1 from employees where id=? and active and access_role='ADMIN'",
        id
      )
    );
  }

  boolean staff(long id) {
    return staff(id, "people.write");
  }

  void active(long employee) {
    com.peoplecore.identity.Access.require(
      exists("select 1 from employees where id=? and active", employee),
      "Select an active employee"
    );
  }

  static final String REVIEW = """
  e.id<>? and e.active and exists(select 1 from employees m where m.id=? and m.active and
  (m.access_role='HR' or (m.access_role='MANAGER' and m.department=e.department and (e.manager_id is null or e.manager_id=m.id))))
  """;

  boolean reviews(long actor, long employee) {
    return (
      permission("operations.review") &&
      exists(
        "select 1 from employees e where e.id=? and " + REVIEW,
        employee,
        actor,
        actor
      )
    );
  }

  void changed(long person, String key, String message) {
    access.log(key);
    notices.notifyUser(person, key, message);
  }
}
