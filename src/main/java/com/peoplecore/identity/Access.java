package com.peoplecore.identity;

import static org.springframework.http.HttpStatus.*;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

@org.springframework.stereotype.Service
public class Access {

  private final JdbcTemplate db;

  Access(JdbcTemplate db) {
    this.db = db;
  }

  String email() {
    return SecurityContextHolder.getContext().getAuthentication().getName();
  }

  public long id() {
    var user = SecurityContextHolder.getContext().getAuthentication();
    var ids = db.queryForList(
      "select id from employees where active=true and email=? and access_role=?",
      Long.class,
      email(),
      user.getAuthorities().iterator().next().getAuthority().substring(5)
    );
    if (ids.isEmpty()) throw new ResponseStatusException(FORBIDDEN);
    return ids.getFirst();
  }

  public void log(String event) {
    id();
    db.update("insert into audit(actor,event) values(?,?)", email(), event);
  }

  public static void require(boolean ok, String error) {
    if (!ok) throw new ResponseStatusException(CONFLICT, error);
  }
}
