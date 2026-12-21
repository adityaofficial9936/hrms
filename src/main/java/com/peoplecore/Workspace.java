package com.peoplecore;

import static org.springframework.http.HttpStatus.*;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@org.springframework.stereotype.Service
class Access {

  final JdbcTemplate db;

  Access(JdbcTemplate db) {
    this.db = db;
  }

  String email() {
    return SecurityContextHolder.getContext().getAuthentication().getName();
  }

  long id() {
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

  void log(String event) {
    id();
    db.update("insert into audit(actor,event) values(?,?)", email(), event);
  }

  static void require(boolean ok, String error) {
    if (!ok) throw new ResponseStatusException(CONFLICT, error);
  }
}

@RestControllerAdvice
class Errors {

  @ExceptionHandler(ResponseStatusException.class)
  org.springframework.http.ResponseEntity<?> failure(
    ResponseStatusException e
  ) {
    return org.springframework.http.ResponseEntity.status(
      e.getStatusCode()
    ).body(Map.of("message", Objects.toString(e.getReason(), "Access denied")));
  }

  @ExceptionHandler(
    org.springframework.dao.DataIntegrityViolationException.class
  )
  @ResponseStatus(CONFLICT)
  Map<String, String> duplicate() {
    return Map.of("message", "Duplicate entry or invalid linked record.");
  }
}

@RestController
@RequestMapping("/api/v1")
@Transactional
class Workspace {

  final Access access;
  final JdbcTemplate db;
  final BCryptPasswordEncoder encoder;

  Workspace(Access a, BCryptPasswordEncoder e) {
    access = a;
    db = a.db;
    encoder = e;
  }

  @GetMapping("/workspace")
  Map<String, Object> workspace() {
    long id = access.id();
    var me = db.queryForMap(
      "select id,name,email,department,title,joined,access_role from employees where id=?",
      id
    );
    String role = me.get("access_role").toString();
    boolean hr = Set.of("ADMIN", "HR").contains(role);
    boolean hiring = hr || role.equals("RECRUITER");
    boolean manager = role.equals("MANAGER");
    var out = new HashMap<String, Object>();
    out.put("me", me);
    out.put("today", LocalDate.now());
    out.put(
      "departments",
      db.queryForList("select * from departments order by name")
    );
    String scope = hr
      ? "1=1"
      : manager
        ? "e.department=(select department from employees where id=" + id + ")"
        : "e.id=" + id;
    out.put(
      "employees",
      db.queryForList(
        "select id,name,email,title,department,joined,active,access_role from employees e where " +
          scope +
          " order by id desc"
      )
    );
    out.put(
      "leaves",
      db.queryForList(
        "select l.*,e.name from leaves l join employees e on e.id=l.employee where " +
          scope +
          " order by l.id desc"
      )
    );
    out.put(
      "reviews",
      db.queryForList(
        "select r.*,e.name from reviews r join employees e on e.id=r.employee where " +
          scope +
          " order by r.id desc"
      )
    );
    out.put(
      "attendance",
      db.queryForList(
        "select a.*,e.name from attendance a join employees e on e.id=a.employee where " +
          scope +
          " and work_day>=? order by work_day desc,arrival desc",
        LocalDate.now().minusDays(34)
      )
    );
    out.put(
      "payroll",
      db.queryForList(
        "select p.*,e.name from payroll p join employees e on e.id=p.employee where " +
          (hr ? "1=1" : "e.id=" + id) +
          " order by period desc"
      )
    );
    if (hiring) {
      out.put("jobs", db.queryForList("select * from jobs order by id desc"));
      out.put(
        "applications",
        db.queryForList(
          "select a.*,j.title from applications a join jobs j on j.id=a.job order by a.id desc"
        )
      );
    }
    if (role.equals("ADMIN")) out.put(
      "audit",
      db.queryForList("select * from audit order by id desc limit 500")
    );
    return out;
  }

  record Department(@NotBlank @Size(max = 80) String name) {}

  @PostMapping("/departments")
  @PreAuthorize("hasRole('ADMIN')")
  void department(@Valid @RequestBody Department d) {
    access.log("Added department " + d.name);
    db.update("insert into departments values(?)", d.name.trim());
  }

  record Member(
    @NotBlank @Size(max = 100) String name,
    @Email @NotBlank @Size(max = 150) String email,
    @NotBlank String department,
    @NotBlank @Size(max = 100) String title,
    @NotNull LocalDate joined,
    @NotNull
    @Pattern(regexp = "ADMIN|HR|MANAGER|RECRUITER|EMPLOYEE")
    String access_role,
    String password,
    Long application
  ) {}

  @PostMapping("/employees")
  @PreAuthorize("hasAnyRole('ADMIN','HR')")
  void create(@Valid @RequestBody Member m) {
    access.log("Added " + m.email);
    Access.require(
      m.access_role.equals("EMPLOYEE") || admin(),
      "Only administrators assign privileged roles"
    );
    Access.require(
      m.password != null &&
        m.password.length() >= 12 &&
        m.password.getBytes().length <= 72,
      "Password requires at least 12 characters and at most 72 bytes"
    );
    db.update(
      "insert into employees(name,email,department,title,joined,access_role,password_hash) values(?,?,?,?,?,?,?)",
      m.name,
      m.email.toLowerCase(Locale.ROOT),
      m.department,
      m.title,
      m.joined,
      m.access_role,
      encoder.encode(m.password)
    );
    if (m.application != null) {
      Access.require(
        m.access_role.equals("EMPLOYEE"),
        "New hires start as employees"
      );
      Access.require(
        db.update(
          """
          update applications set stage='Employee Created',employee_id=(select id from employees where email=?)
          where id=? and email=? and stage='Onboarding' and employee_id is null
          """,
          m.email.toLowerCase(Locale.ROOT),
          m.application,
          m.email.toLowerCase(Locale.ROOT)
        ) == 1,
        "Application is unavailable or email changed"
      );
      access.log("Completed onboarding #" + m.application);
    }
  }

  record Password(
    @NotBlank String current,
    @NotBlank @Size(min = 12, max = 72) String password
  ) {}

  @PostMapping("/password")
  void password(@Valid @RequestBody Password change) {
    long id = access.id();
    String hash = db.queryForObject(
      "select password_hash from employees where id=? for update",
      String.class,
      id
    );
    Access.require(
      encoder.matches(change.current, hash),
      "Incorrect current password"
    );
    Access.require(
      change.password.getBytes().length <= 72,
      "Password exceeds 72 bytes"
    );
    db.update(
      "update employees set password_hash=? where id=?",
      encoder.encode(change.password),
      id
    );
    access.log("Changed password");
  }

  boolean admin() {
    return SecurityContextHolder.getContext()
      .getAuthentication()
      .getAuthorities()
      .stream()
      .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
  }

  @PatchMapping("/employees/{id}")
  @PreAuthorize("hasAnyRole('ADMIN','HR')")
  void edit(@PathVariable long id, @Valid @RequestBody Member m) {
    access.log(
      "Updated employee " + id + " · " + m.department + " · " + m.title
    );
    Access.require(
      db.update(
        "update employees set name=?,department=?,title=?,joined=? where id=? and (access_role='EMPLOYEE' or ?)",
        m.name,
        m.department,
        m.title,
        m.joined,
        id,
        admin()
      ) == 1,
      "Cannot edit this account"
    );
  }

  @PostMapping("/employees/{id}/deactivate")
  @PreAuthorize("hasRole('ADMIN')")
  void disable(@PathVariable long id) {
    Access.require(id != access.id(), "Cannot deactivate yourself");
    access.log("Deactivated employee " + id);
    Access.require(
      db.update(
        "update employees set active=false where id=? and active=true",
        id
      ) == 1,
      "Account unavailable"
    );
  }
}
