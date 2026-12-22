package com.peoplecore.identity;

import static org.springframework.http.HttpStatus.*;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CompanyScope {

  public record Grant(
    UUID session,
    UUID account,
    UUID company,
    String slug,
    long employee,
    String email,
    String role,
    List<String> permissions
  ) implements java.security.Principal {
    public String getName() {
      return email;
    }
  }

  private final JdbcTemplate db;

  public CompanyScope(JdbcTemplate db) {
    this.db = db;
  }

  void bind(UUID id) {
    if (
      !TransactionSynchronizationManager.isActualTransactionActive()
    ) throw new IllegalStateException("Company transaction required");
    String current = db.queryForObject(
      "select current_setting('peoplecore.tenant',true)",
      String.class
    );
    if (
      current != null && !current.isBlank() && !current.equals(id.toString())
    ) throw new ResponseStatusException(FORBIDDEN);
    db.queryForObject(
      "select set_config('peoplecore.tenant',?,true)",
      String.class,
      id.toString()
    );
  }

  public void publicCompany(String slug) {
    var ids = db.queryForList(
      "select id from companies where slug=? and active",
      UUID.class,
      slug
    );
    if (ids.size() != 1) throw new ResponseStatusException(
      NOT_FOUND,
      "Company unavailable"
    );
    bind(ids.getFirst());
  }

  @Transactional
  public Grant resolve(UUID session, UUID company) {
    var rows = db.queryForList(
      """
      select a.id,a.email,c.slug,m.employee from login_sessions s
      join accounts a on a.id=s.account_id
      join memberships m on m.account_id=a.id and m.tenant_id=s.tenant_id
      join companies c on c.id=m.tenant_id
      where s.id=? and c.id=? and not s.revoked and s.expires>now()
      and a.verified and m.active and c.active
      """,
      session,
      company
    );
    if (rows.isEmpty()) throw new ResponseStatusException(
      UNAUTHORIZED,
      "Session expired"
    );
    var row = rows.getFirst();
    bind(company);
    var roles = db.queryForList(
      "select access_role from employees where id=? and email=? and active and not exists(select 1 from departures x where x.employee=employees.id and x.cutoff<=current_timestamp)",
      String.class,
      row.get("employee"),
      row.get("email")
    );
    if (roles.isEmpty()) throw new ResponseStatusException(
      UNAUTHORIZED,
      "Membership unavailable"
    );
    String role = roles.getFirst();
    return new Grant(
      session,
      (UUID) row.get("id"),
      company,
      (String) row.get("slug"),
      (Long) row.get("employee"),
      (String) row.get("email"),
      role,
      db.queryForList(
        "select permission from role_permissions where role_name=? order by permission",
        String.class,
        role
      )
    );
  }

  void event(UUID account, UUID tenant, String action) {
    db.update(
      "insert into security_events(account_id,tenant_id,action) values(?,?,?)",
      account,
      tenant,
      action
    );
  }
}
