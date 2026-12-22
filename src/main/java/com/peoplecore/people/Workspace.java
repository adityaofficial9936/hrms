package com.peoplecore.people;

import static org.springframework.http.HttpStatus.*;

import com.peoplecore.identity.Access;
import com.peoplecore.organization.Organization;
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

@RestController
@RequestMapping("/api/v1")
@Transactional
class Workspace {

  final Access access;
  final JdbcTemplate db;
  final BCryptPasswordEncoder encoder;

  final Organization org;
  final Employment employment;
  final com.peoplecore.onboarding.Joining joining;

  private final com.peoplecore.platform.Entitlements limits;

  Workspace(
    com.peoplecore.platform.Entitlements limits,
    Access a,
    BCryptPasswordEncoder e,
    JdbcTemplate db,
    Organization org,
    Employment employment,
    com.peoplecore.onboarding.Joining joining
  ) {
    this.limits = limits;
    this.joining = joining;
    this.org = org;
    this.employment = employment;
    access = a;
    this.db = db;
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
    boolean hiring =
      (hr || role.equals("RECRUITER")) &&
      (!access.shared() ||
        access.grant().permissions().contains("hiring.write"));
    boolean manager = role.equals("MANAGER");
    var out = new HashMap<String, Object>();
    out.put("me", me);
    if (access.shared()) {
      out.put("company", access.grant().company());
      out.put("session", access.grant().session());
      out.put("slug", access.grant().slug());
      out.put(
        "authenticator",
        db.queryForObject(
          "select authenticator is not null from accounts where id=?",
          Boolean.class,
          access.grant().account()
        )
      );
      access.log("Viewed workspace including scoped payroll");
    }
    out.put("settings", org.settings());
    out.put("catalog", org.items());
    if (hr) out.put(
      "pendingProfiles",
      db.queryForList(
        "select employee from profile_changes where status='Pending'",
        Long.class
      )
    );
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
        "select id,name,email,title,department,joined,active,access_role,manager_id,employee_code,employment_type,probation_end,office,legal_entity,grade,business_unit,cost_center,revision from employees e where " +
          scope +
          " order by id desc"
      )
    );
    out.put(
      "leaves",
      db.queryForList(
        "select l.id,l.employee,l.kind,l.starts,l.ends,l.reason,l.status,l.review_stage,l.first_reviewer,l.delegate_id,l.delegated_until,coalesce(l.duration_minutes,l.days*480)/480.0 as days,e.name,p.effective as policy_date from leaves l join employees e on e.id=l.employee left join leave_policies p on p.id=l.policy_id where " +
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
    out.put(
      "internalJobs",
      db.queryForList(
        "select id,title,location,department,description from jobs where internal_only and status='Open' order by id desc"
      )
    );
    if (hiring) {
      String visibility = hr ? "1=1" : "j.recruiter=" + id;
      out.put(
        "jobs",
        db.queryForList(
          "select j.*,e.name as assigned from jobs j left join employees e on e.id=j.recruiter where " +
            visibility +
            " order by j.id desc"
        )
      );
      out.put(
        "applications",
        db.queryForList(
          """
          select a.id,a.job,a.name,a.email,a.stage,a.interview,a.applied_at,a.hired_at,a.source_name,a.verification,
          (a.portal_hash is not null) as portal,(a.pool_consent and a.valid_until>current_timestamp and a.stage not in ('Withdrawn','Employee Created')) as pooled,j.title from applications a join jobs j on j.id=a.job where
          """ +
            visibility +
            " order by a.id desc"
        )
      );
      out.put(
        "agencies",
        db.queryForList(
          "select id,name,contact,active from hiring_agencies order by name"
        )
      );
      out.put(
        "assessments",
        db.queryForList(
          "select id,title,minutes,pass_percent,penalty,author from assessment_bank order by created desc"
        )
      );
      out.put(
        "reviewers",
        db.queryForList(
          "select id,name,access_role from employees where active and access_role in ('ADMIN','HR','RECRUITER') order by name"
        )
      );
    }
    if (
      role.equals("ADMIN") &&
      (!access.shared() || access.grant().permissions().contains("audit.read"))
    ) out.put(
      "audit",
      db.queryForList("select * from audit order by id desc limit 500")
    );
    return out;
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
    Integer revision,
    Long application
  ) {}

  @PostMapping("/employees")
  @PreAuthorize("hasAnyRole('ADMIN','HR')")
  void create(@Valid @RequestBody Member m) {
    access.id();
    if (m.application != null) {
      Access.require(
        m.access_role.equals("EMPLOYEE"),
        "New hires start as employees"
      );
      if (
        joining.converted(
          m.application,
          m.name,
          m.email.toLowerCase(Locale.ROOT),
          m.title,
          m.department,
          m.joined
        )
      ) return;
    }
    limits.employee();
    access.log("Added " + m.email);
    Access.require(
      m.access_role.equals("EMPLOYEE") || admin(),
      "Only administrators assign privileged roles"
    );
    Access.require(
      access.shared() ||
        (m.password != null &&
          m.password.length() >= 12 &&
          m.password.getBytes().length <= 72),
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
      access.shared() ? "!" : encoder.encode(m.password)
    );
    employment.register(
      m.email.toLowerCase(Locale.ROOT),
      org.settings().prefix()
    );
    if (m.application != null) {
      Access.require(
        m.access_role.equals("EMPLOYEE"),
        "New hires start as employees"
      );
      Access.require(
        db.update(
          """
          update applications set stage='Employee Created',hired_at=current_timestamp,portal_hash=null,employee_id=(select id from employees where email=?)
          where id=? and email=? and stage='Onboarding' and employee_id is null
          """,
          m.email.toLowerCase(Locale.ROOT),
          m.application,
          m.email.toLowerCase(Locale.ROOT)
        ) == 1,
        "Application is unavailable or email changed"
      );
      joining.finish(m.application);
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
    if (access.shared()) {
      access.changePassword(change.current, change.password, encoder);
      return;
    }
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
    access.log("Updated employee #" + id);
    org.lock();
    Access.require(m.revision != null, "Refresh before editing");
    Access.require(
      db.queryForObject(
        "select count(*) from employees where id=? and active and revision=? and (probation_end is null or probation_end>=?)",
        Integer.class,
        id,
        m.revision,
        m.joined
      ) == 1,
      "Record changed or joining date after probation"
    );
    String before = employment.snapshot(id);
    Access.require(
      db.update(
        "update employees set name=?,department=?,title=?,joined=?,revision=revision+1 where id=? and revision=? and (access_role='EMPLOYEE' or ?)",
        m.name,
        m.department,
        m.title,
        m.joined,
        id,
        m.revision,
        admin()
      ) == 1,
      "Cannot edit this account"
    );
    employment.event(
      id,
      "Employment updated",
      before + " → " + employment.snapshot(id)
    );
  }

  @PostMapping("/employees/{id}/deactivate")
  @PreAuthorize("hasRole('ADMIN')")
  void disable(@PathVariable long id) {
    Access.require(id != access.id(), "Cannot deactivate yourself");
    access.log("Deactivated employee " + id);
    org.lock();
    Access.require(
      db.queryForObject(
        "select count(*) from employees where manager_id=? and active",
        Integer.class,
        id
      ) == 0,
      "Reassign direct reports before deactivation"
    );
    access.disable(id);
    Access.require(
      db.update(
        "update employees set active=false where id=? and active=true",
        id
      ) == 1,
      "Account unavailable"
    );
    employment.event(id, "Deactivated", "Account access removed");
  }
}
