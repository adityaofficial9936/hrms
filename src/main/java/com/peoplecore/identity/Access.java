package com.peoplecore.identity;

import static org.springframework.http.HttpStatus.*;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

@org.springframework.stereotype.Service
public class Access {

  private final JdbcTemplate db;

  private final CompanyScope scope;
  private final boolean shared;

  Access(
    JdbcTemplate db,
    CompanyScope scope,
    org.springframework.core.env.Environment environment
  ) {
    this.scope = scope;
    this.shared = environment.matchesProfiles("shared");
    this.db = db;
  }

  String email() {
    return SecurityContextHolder.getContext().getAuthentication().getName();
  }

  public long id() {
    var user = SecurityContextHolder.getContext().getAuthentication();
    if (shared) {
      var g = grant();
      var checked = scope.resolve(g.session(), g.company());
      if (!checked.equals(g)) throw new ResponseStatusException(FORBIDDEN);
      return g.employee();
    }
    var ids = db.queryForList(
      "select id from employees where active=true and email=? and access_role=? and not exists(select 1 from departures x where x.employee=employees.id and x.cutoff<=current_timestamp)",
      Long.class,
      email(),
      user.getAuthorities().iterator().next().getAuthority().substring(5)
    );
    if (ids.isEmpty()) throw new ResponseStatusException(FORBIDDEN);
    return ids.getFirst();
  }

  public boolean shared() {
    return shared;
  }

  public CompanyScope.Grant grant() {
    var principal = SecurityContextHolder.getContext()
      .getAuthentication()
      .getPrincipal();
    if (
      !(principal instanceof CompanyScope.Grant g)
    ) throw new ResponseStatusException(FORBIDDEN);
    return g;
  }

  public void publicCompany(String slug) {
    if (shared) scope.publicCompany(slug);
  }

  public void link(String email) {
    if (!shared) return;
    db.update(
      "insert into accounts(email) values(?) on conflict(email) do nothing",
      email
    );
    db.update(
      "insert into memberships(account_id,tenant_id,employee) select a.id,e.tenant_id,e.id from accounts a join employees e on e.email=a.email where a.email=?",
      email
    );
  }

  public void disable(long employee) {
    if (!shared) return;
    var g = grant();
    db.update(
      "update memberships set active=false where tenant_id=? and employee=?",
      g.company(),
      employee
    );
    db.update(
      "update login_sessions set revoked=true where tenant_id=? and account_id=(select account_id from memberships where tenant_id=? and employee=?)",
      g.company(),
      g.company(),
      employee
    );
  }

  public void changePassword(
    String current,
    String password,
    org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder encoder
  ) {
    var g = grant();
    AccountService.validatePassword(password);
    var hash = db.queryForObject(
      "select password_hash from accounts where id=? for update",
      String.class,
      g.account()
    );
    require(encoder.matches(current, hash), "Incorrect current password");
    db.update(
      "update accounts set password_hash=? where id=?",
      encoder.encode(password),
      g.account()
    );
    db.update(
      "update login_sessions set revoked=true where account_id=?",
      g.account()
    );
    db.update("delete from challenges where account_id=?", g.account());
    scope.event(g.account(), g.company(), "PASSWORD_CHANGED");
  }

  public void log(String event) {
    id();
    db.update("insert into audit(actor,event) values(?,?)", email(), event);
  }

  public static void require(boolean ok, String error) {
    if (!ok) throw new ResponseStatusException(CONFLICT, error);
  }
}
