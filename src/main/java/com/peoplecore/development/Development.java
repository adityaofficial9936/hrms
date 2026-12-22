package com.peoplecore.development;

import static org.springframework.http.HttpStatus.FORBIDDEN;

import com.peoplecore.identity.Access;
import com.peoplecore.organization.Organization;
import com.peoplecore.workflow.Notifications;
import java.time.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
class Development {

  final Access access;
  final Organization org;
  final Notifications notices;
  final JdbcTemplate db;

  Development(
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
}
