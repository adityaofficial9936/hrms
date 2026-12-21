package com.peoplecore.people;

import com.peoplecore.identity.Access;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
class Directory {

  private final DirectoryQuery query;

  Directory(DirectoryQuery query) {
    this.query = query;
  }

  @GetMapping("/api/v1/employees")
  @PreAuthorize("hasAnyRole('ADMIN','HR')")
  DirectoryQuery.Page list(
    @RequestParam(defaultValue = "0") long after,
    @RequestParam(defaultValue = "25") int limit
  ) {
    return query.list(after, limit);
  }
}

@org.springframework.stereotype.Service
class DirectoryQuery {

  record Member(long id, String name, String title, String department) {}

  record Page(List<Member> items, Long nextCursor) {}

  private final Access access;
  private final JdbcTemplate db;

  DirectoryQuery(Access access, JdbcTemplate db) {
    this.access = access;
    this.db = db;
  }

  @Transactional(readOnly = true)
  Page list(long after, int limit) {
    access.id();
    if (
      after < 0 || limit < 1 || limit > 100
    ) throw new ResponseStatusException(
      HttpStatus.BAD_REQUEST,
      "Use a nonnegative cursor and a limit from 1 to 100."
    );
    var items = db.query(
      "select id,name,title,department from employees where active=true and id>? order by id limit ?",
      (rs, i) ->
        new Member(
          rs.getLong(1),
          rs.getString(2),
          rs.getString(3),
          rs.getString(4)
        ),
      after,
      limit + 1
    );
    boolean more = items.size() > limit;
    if (more) items.removeLast();
    return new Page(items, more ? items.getLast().id() : null);
  }
}
