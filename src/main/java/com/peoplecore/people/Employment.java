package com.peoplecore.people;

import static com.peoplecore.identity.Access.require;

import com.peoplecore.identity.Access;
import com.peoplecore.organization.Organization;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
class Employment {

  private final Access access;
  private final JdbcTemplate db;
  private final Organization org;

  final com.peoplecore.workflow.Notifications alerts;

  Employment(
    Access access,
    JdbcTemplate db,
    Organization org,
    com.peoplecore.workflow.Notifications alerts
  ) {
    this.alerts = alerts;
    this.access = access;
    this.db = db;
    this.org = org;
  }

  void event(long employee, String action, String details) {
    db.update(
      "insert into employment_history(employee,event,details,actor) values(?,?,?,?)",
      employee,
      action,
      details,
      access.id()
    );
  }

  void register(String email, String prefix) {
    long id = db.queryForObject(
      "select id from employees where email=?",
      Long.class,
      email
    );
    db.update(
      "update employees set employee_code=? where id=?",
      prefix + "-" + id,
      id
    );
    access.link(email);
    event(id, "Joined", snapshot(id));
  }

  String snapshot(long employee) {
    return db.queryForObject(
      """
      select e.department,e.title,e.employment_type,m.name,e.office,e.grade,e.legal_entity,e.business_unit,e.cost_center
      from employees e left join employees m on e.manager_id=m.id where e.id=?
      """,
      (rs, i) -> {
        var parts = new ArrayList<String>();
        for (int k = 1; k <= 9; k++) if (rs.getString(k) != null) parts.add(
          (k == 4 ? "Reports to " : "") + rs.getString(k)
        );
        return String.join(" · ", parts);
      },
      employee
    );
  }

  record Assignment(
    @Min(0) @NotNull Integer revision,
    Long manager_id,
    @NotNull
    @Pattern(regexp = "Permanent|Temporary|Contract|Intern")
    String employment_type,
    LocalDate probation_end,
    String office,
    String grade,
    String legal_entity,
    String business_unit,
    String cost_center
  ) {}

  String reference(String kind, String value) {
    if (value == null || value.isBlank()) return null;
    require(
      db.queryForObject(
        "select count(*) from org_items where kind=? and name=?",
        Integer.class,
        kind,
        value
      ) == 1,
      "Unknown " + kind
    );
    return value;
  }

  void assign(long id, Assignment input) {
    long actor = access.id();
    org.lock();
    lockEmployee(id);
    var managers = new HashMap<Long, Long>();
    db.query("select id,manager_id from employees where active=true", rs -> {
      managers.put(rs.getLong(1), rs.getObject(2, Long.class));
    });
    require(managers.containsKey(id), "Employee inactive");
    String role = role(actor);
    require(
      role.equals("ADMIN") || role(id).equals("EMPLOYEE"),
      "Cannot change a privileged account"
    );
    Set<Long> visited = new HashSet<>(Set.of(id));
    for (
      Long current = input.manager_id;
      current != null;
      current = managers.get(current)
    ) {
      require(managers.containsKey(current), "Manager unavailable");
      require(visited.add(current), "Reporting cycle detected");
    }
    LocalDate joined = db.queryForObject(
      "select joined from employees where id=?",
      LocalDate.class,
      id
    );
    require(
      input.probation_end == null || !input.probation_end.isBefore(joined),
      "Probation cannot end before joining"
    );
    String before = snapshot(id);
    require(
      db.update(
        """
        update employees set manager_id=?,employment_type=?,probation_end=?,office=?,grade=?,legal_entity=?,business_unit=?,cost_center=?,revision=revision+1
        where id=? and revision=?
        """,
        input.manager_id,
        input.employment_type,
        input.probation_end,
        reference("Office", input.office),
        reference("Grade", input.grade),
        reference("Legal entity", input.legal_entity),
        reference("Business unit", input.business_unit),
        reference("Cost center", input.cost_center),
        id,
        input.revision
      ) == 1,
      "Record changed. Refresh and retry."
    );
    event(id, "Assignment", before + " → " + snapshot(id));
    access.log("Updated assignment #" + id);
  }

  private void lockEmployee(long id) {
    if (
      db
        .queryForList(
          "select id from employees where id=? for update",
          Long.class,
          id
        )
        .isEmpty()
    ) throw new ResponseStatusException(
      HttpStatus.NOT_FOUND,
      "Employee unavailable"
    );
  }

  private String role(long id) {
    return db.queryForObject(
      "select access_role from employees where id=?",
      String.class,
      id
    );
  }

  Map<String, Object> profile(long employee) {
    long actor = access.id();
    boolean staff = Set.of("ADMIN", "HR").contains(role(actor));
    if (actor != employee && !staff) throw new ResponseStatusException(
      HttpStatus.FORBIDDEN
    );
    lockEmployee(employee);
    var out = new HashMap<String, Object>();
    out.put(
      "history",
      db.queryForList(
        "select event,details,created from employment_history where employee=? order by id desc limit 100",
        employee
      )
    );
    out.put(
      "changes",
      db.queryForList(
        "select id,phone,emergency,education,previous_employment,skills,status,created from profile_changes where employee=? order by id desc limit 30",
        employee
      )
    );
    out.put(
      "current",
      db.queryForList(
        "select phone,emergency,education,previous_employment,skills from profile_changes where employee=? and status='Approved' order by id desc limit 1",
        employee
      )
    );
    out.put(
      "records",
      db.queryForList(
        "select kind,effective,details,amount,currency from personnel_records where employee=? order by effective desc,id desc limit 100",
        employee
      )
    );
    access.log("Read personnel profile #" + employee);
    return out;
  }

  record Change(
    @Size(max = 40) String phone,
    @Size(max = 200) String emergency,
    @Size(max = 500) String education,
    @Size(max = 500) String previous_employment,
    @Size(max = 500) String skills
  ) {}

  void submit(Change c) {
    long id = access.id();
    lockEmployee(id);
    require(
      db.queryForObject(
        "select count(*) from profile_changes where employee=? and status='Pending'",
        Integer.class,
        id
      ) == 0,
      "A change is already awaiting review"
    );
    db.update(
      "insert into profile_changes(employee,phone,emergency,education,previous_employment,skills,status) values(?,?,?,?,?,?,'Pending')",
      id,
      c.phone,
      c.emergency,
      c.education,
      c.previous_employment,
      c.skills
    );
    event(id, "Profile submitted", "Awaiting HR review");
  }

  void decide(long change, String decision) {
    long actor = access.id();
    require(
      Set.of("Approved", "Rejected").contains(decision),
      "Invalid decision"
    );
    var ids = db.queryForList(
      "select employee from profile_changes where id=? and employee<>? and status='Pending' for update",
      Long.class,
      change,
      actor
    );
    require(ids.size() == 1, "Request unavailable or self-approval");
    db.update(
      "update profile_changes set status=?,reviewer=? where id=?",
      decision,
      actor,
      change
    );
    event(
      ids.getFirst(),
      "Profile " + decision.toLowerCase(Locale.ROOT),
      "Request #" + change
    );
    alerts.notifyUser(
      ids.getFirst(),
      "profile:" + change,
      "Your profile update was " + decision.toLowerCase(Locale.ROOT) + "."
    );
    access.log("Profile " + decision + " #" + change);
  }

  record RecordInput(
    @NotNull
    @Pattern(
      regexp = "Contract|Confirmation|Salary revision|Bank ending|ID ending|Custom field"
    )
    String kind,
    @NotNull LocalDate effective,
    @NotBlank @Size(max = 500) String details,
    @Positive @Digits(integer = 11, fraction = 2) BigDecimal amount
  ) {}

  void addRecord(long id, RecordInput r) {
    long actor = access.id();
    lockEmployee(id);
    boolean salary = r.kind.equals("Salary revision");
    require(actor != id, "A different HR officer must record this change");
    require(
      role(actor).equals("ADMIN") || role(id).equals("EMPLOYEE"),
      "Privileged account"
    );
    require(
      salary == (r.amount != null),
      "Provide an amount only for salary revisions"
    );
    if (r.kind.endsWith("ending")) require(
      r.details.matches("[0-9]{4}"),
      "Only the final four digits are accepted"
    );
    if (r.kind.equals("Custom field")) {
      int sep = r.details.indexOf('=');
      require(sep > 0 && sep < r.details.length() - 1, "Use Field=value");
      reference("Custom field", r.details.substring(0, sep));
    }
    db.update(
      "insert into personnel_records(employee,kind,effective,details,amount,currency,actor) values(?,?,?,?,?,?,?)",
      id,
      r.kind,
      r.effective,
      r.details,
      r.amount,
      salary ? org.settings().currency() : null,
      actor
    );
    event(id, r.kind, "Effective " + r.effective);
    access.log("Added personnel record #" + id);
  }
}

@RestController
@RequestMapping("/api/v1")
class EmploymentApi {

  final Employment service;

  EmploymentApi(Employment service) {
    this.service = service;
  }

  @GetMapping("/profiles/{id}")
  Map<String, Object> profile(@PathVariable long id) {
    return service.profile(id);
  }

  @PostMapping("/profiles/me/changes")
  void submit(@RequestBody @Valid Employment.Change c) {
    service.submit(c);
  }

  @PostMapping("/profiles/changes/{id}/{decision}")
  @PreAuthorize("hasAnyRole('ADMIN','HR')")
  void decide(@PathVariable long id, @PathVariable String decision) {
    service.decide(id, decision);
  }

  @PostMapping("/profiles/{id}/records")
  @PreAuthorize("hasAnyRole('ADMIN','HR')")
  void record(
    @PathVariable long id,
    @Valid @RequestBody Employment.RecordInput body
  ) {
    service.addRecord(id, body);
  }

  @PostMapping("/profiles/{id}/assignment")
  @PreAuthorize("hasAnyRole('ADMIN','HR')")
  void assign(
    @PathVariable long id,
    @Valid @RequestBody Employment.Assignment input
  ) {
    service.assign(id, input);
  }
}
