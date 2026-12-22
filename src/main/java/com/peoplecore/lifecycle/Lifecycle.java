package com.peoplecore.lifecycle;

import static com.peoplecore.identity.Access.require;
import static org.springframework.http.HttpStatus.FORBIDDEN;

import com.peoplecore.identity.Access;
import com.peoplecore.organization.Organization;
import com.peoplecore.workflow.Notifications;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
class Lifecycle {

  private final Access access;
  private final Organization org;
  private final JdbcTemplate db;
  private final Notifications notices;

  Lifecycle(
    Access access,
    Organization org,
    JdbcTemplate db,
    Notifications notices
  ) {
    this.access = access;
    this.org = org;
    this.db = db;
    this.notices = notices;
  }

  private LocalDate today() {
    return LocalDate.now(ZoneId.of(org.settings().zone()));
  }

  private boolean exists(String sql, Object... args) {
    return db.queryForObject("select exists(" + sql + ")", Boolean.class, args);
  }

  private boolean allowed(long actor, String grant) {
    return (
      (!access.shared() || access.grant().permissions().contains(grant)) &&
      exists(
        "select 1 from employees where id=? and active and (access_role='ADMIN' or (access_role='HR' and ?))",
        actor,
        grant.equals("planning.manage")
      )
    );
  }

  private void allow(boolean ok) {
    if (!ok) throw new ResponseStatusException(FORBIDDEN);
  }

  private long write(String grant) {
    long actor = access.id();
    org.lock();
    if (grant != null) allow(allowed(actor, grant));
    return actor;
  }

  private static final String ADMIN = "exit.manage",
    STAFF = "planning.manage",
    PRIVATE = "succession.manage";

  record Request(
    @NotNull LocalDate lastDay,
    @NotBlank @Size(max = 400) String reason
  ) {}

  enum Action {
    Withdraw,
    Decline,
    Schedule,
    Handover,
    Interview,
    VerifyHandover,
    Department,
    Finance,
    Archive,
  }

  record Step(
    @NotNull Action action,
    LocalDate lastDay,
    @Size(max = 500) String note,
    Boolean rehire,
    @PositiveOrZero @Digits(integer = 12, fraction = 2) BigDecimal settlement,
    @PositiveOrZero @Digits(integer = 12, fraction = 2) BigDecimal encashment
  ) {}

  Map<String, Object> exits() {
    long actor = access.id();
    boolean admin = allowed(actor, ADMIN);
    var rows = db.queryForList(
      """
      select x.id,x.employee,e.name,e.title,e.joined,x.state,x.submitted,x.last_day,x.reason,x.cutoff,x.handover,x.interview,
      x.department_ok is not null as department_done,x.finance_ok is not null as finance_done,x.settlement,x.encashment,x.currency,
      case when ? and x.employee<>? then x.rehire end as rehire,
      (select count(*) from assets a where a.holder=x.employee) as outstanding,
      (select count(*) from employees r where r.manager_id=x.employee and r.active) as reports,
      case when x.cutoff<=current_timestamp then true else false end as expired
      from departures x join employees e on e.id=x.employee where x.employee=? or ? order by x.submitted desc
      """,
      admin,
      actor,
      actor,
      admin
    );
    return Map.of(
      "admin",
      admin,
      "rows",
      rows,
      "today",
      today(),
      "zone",
      org.settings().zone()
    );
  }

  UUID request(Request r) {
    long actor = write(null);
    LocalDate day = today();
    require(!r.lastDay.isBefore(day), "Last day cannot be in the past");
    require(
      !exists("select 1 from departures where pending_employee=?", actor),
      "An exit is already open"
    );
    UUID id = UUID.randomUUID();
    db.update(
      "insert into departures(id,employee,pending_employee,submitted,last_day,reason,currency) values(?,?,?,?,?,?,?)",
      id,
      actor,
      actor,
      day,
      r.lastDay,
      r.reason.strip(),
      org.settings().currency()
    );
    access.log("Requested departure " + id);
    return id;
  }

  void step(UUID id, Step s) {
    boolean self = Set.of(
      Action.Withdraw,
      Action.Handover,
      Action.Interview
    ).contains(s.action);
    long actor = write(self ? null : ADMIN);
    var rows = db.queryForList(
      "select employee,state,last_day from departures where id=? for update",
      id
    );
    allow(!rows.isEmpty());
    var r = rows.getFirst();
    long employee = (long) r.get("employee");
    allow(self == (employee == actor));
    boolean initial = Set.of(
      Action.Schedule,
      Action.Decline,
      Action.Withdraw
    ).contains(s.action);
    require(
      r.get("state").equals(initial ? "Requested" : "Scheduled"),
      "Exit stage changed"
    );
    int changed = switch (s.action) {
      case Withdraw, Decline -> db.update(
        "update departures set state=?,pending_employee=null where id=?",
        self ? "Withdrawn" : "Declined",
        id
      );
      case Schedule -> {
        require(
          s.lastDay != null &&
            !s.lastDay.isBefore(today()) &&
            !s.lastDay.isAfter(
              ((java.sql.Date) r.get("last_day")).toLocalDate()
            ),
          "Use the requested date or an earlier agreed day"
        );
        require(
          !exists(
            "select 1 from employees where manager_id=? and active",
            employee
          ),
          "Reassign direct reports first"
        );
        var cutoff = s.lastDay
          .plusDays(1)
          .atStartOfDay(ZoneId.of(org.settings().zone()))
          .toOffsetDateTime();
        yield db.update(
          "update departures set state='Scheduled',approver=?,cutoff=?,last_day=? where id=?",
          actor,
          cutoff,
          s.lastDay,
          id
        );
      }
      case Handover, Interview -> {
        require(s.note != null && !s.note.isBlank(), "Enter a note");
        yield db.update(
          s.action == Action.Handover
            ? "update departures set handover=? where id=? and handover is null"
            : "update departures set interview=? where id=? and interview is null",
          s.note.strip(),
          id
        );
      }
      case VerifyHandover -> {
        require(
          s.note != null && s.note.length() <= 470 && !s.note.isBlank(),
          "Describe the verified handover"
        );
        yield db.update(
          "update departures set handover=? where id=? and handover is null and cutoff<=current_timestamp",
          "Administrator verified: " + s.note.strip(),
          id
        );
      }
      case Department -> db.update(
        "update departures set department_ok=? where id=? and department_ok is null and handover is not null",
        actor,
        id
      );
      case Finance -> {
        require(
          s.settlement != null && s.encashment != null,
          "Enter both simulation amounts"
        );
        yield db.update(
          "update departures set finance_ok=?,settlement=?,encashment=? where id=? and finance_ok is null",
          actor,
          s.settlement,
          s.encashment,
          id
        );
      }
      case Archive -> {
        require(
          s.rehire != null &&
            !exists("select 1 from assets where holder=?", employee) &&
            !exists(
              "select 1 from employees where manager_id=? and active",
              employee
            ),
          "Check equipment, reporting lines and rehire decision"
        );
        int n = db.update(
          "update departures set state='Archived',rehire=?,pending_employee=null where id=? and department_ok is not null and finance_ok is not null and cutoff<=current_timestamp",
          s.rehire,
          id
        );
        require(n == 1, "Wait for cutoff and finish clearances");
        access.disable(employee);
        db.update("update employees set active=false where id=?", employee);
        yield n;
      }
    };
    require(changed == 1, "Already recorded or prerequisite missing");
    access.log("Exit " + s.action + " " + id);
    if (
      !self &&
      s.action != Action.Archive &&
      !exists(
        "select 1 from departures where id=? and cutoff<=current_timestamp",
        id
      )
    ) notices.notifyUser(
      employee,
      "departure:" + id + ":" + s.action,
      "Your exit checklist was updated."
    );
  }

  record Plan(
    @NotBlank @Size(max = 100) String title,
    @NotNull
    @Pattern(regexp = "All|Permanent|Temporary|Contract|Intern")
    String eligibility,
    @NotNull LocalDate opens,
    @NotNull LocalDate closes,
    @NotNull LocalDate starts,
    @NotNull LocalDate ends,
    @NotNull
    @PositiveOrZero
    @Digits(integer = 12, fraction = 2)
    BigDecimal monthly
  ) {}

  record Election(@NotNull @Min(0) @Max(99) Integer dependents) {}

  private static final String ELIGIBLE = """
  e.active and (p.eligibility='All' or p.eligibility=e.employment_type) and e.joined<=p.starts
  and ? between p.opens and p.closes and not exists(select 1 from departures x where x.employee=e.id and x.cutoff is not null and x.last_day<p.starts)
  """;

  Map<String, Object> benefits() {
    long actor = access.id();
    boolean staff = allowed(actor, STAFF);
    return Map.of(
      "staff",
      staff,
      "today",
      today(),
      "currency",
      org.settings().currency(),
      "plans",
      db.queryForList(
        """
        select p.id,p.title,p.eligibility,p.opens,p.closes,p.starts,p.ends,p.monthly,p.currency,c.dependents,c.elected,
        case when ? then (select count(*) from benefit_choices b where b.plan_id=p.id) end as selections,
        """ +
          "(" +
          ELIGIBLE +
          ") as eligible from benefit_plans p join employees e on e.id=? left join benefit_choices c on c.plan_id=p.id and c.employee=e.id order by p.starts desc",
        staff,
        today(),
        actor
      )
    );
  }

  UUID plan(Plan t) {
    write(STAFF);
    require(
      !t.opens.isAfter(t.closes) &&
        !t.closes.isAfter(t.starts) &&
        !t.starts.isAfter(t.ends) &&
        !t.closes.isBefore(today()),
      "Check enrollment and coverage dates"
    );
    UUID id = UUID.randomUUID();
    db.update(
      "insert into benefit_plans(id,title,eligibility,opens,closes,starts,ends,monthly,currency) values(?,?,?,?,?,?,?,?,?)",
      id,
      t.title.strip(),
      t.eligibility,
      t.opens,
      t.closes,
      t.starts,
      t.ends,
      t.monthly,
      org.settings().currency()
    );
    access.log("Published benefit " + id);
    return id;
  }

  void enroll(UUID id, Election e) {
    long actor = write(null);
    LocalDate day = today();
    require(
      exists(
        "select 1 from benefit_plans p join employees e on e.id=? where p.id=? and " +
          ELIGIBLE,
        actor,
        id,
        day
      ),
      "Enrollment closed or ineligible"
    );
    require(
      !exists(
        "select 1 from benefit_choices c join benefit_plans a on a.id=c.plan_id join benefit_plans b on b.id=? where c.employee=? and lower(a.title)=lower(b.title) and a.starts<=b.ends and a.ends>=b.starts",
        id,
        actor
      ),
      "Already covered for this plan"
    );
    db.update(
      "insert into benefit_choices(id,employee,plan_id,dependents,elected) values(?,?,?,?,?)",
      UUID.randomUUID(),
      actor,
      id,
      e.dependents,
      day
    );
    access.log("Recorded benefit selection");
  }

  record Target(
    @NotBlank @Size(max = 80) String department,
    @NotBlank @Size(max = 80) String title,
    @NotNull LocalDate horizon,
    @Positive int seats,
    @NotNull
    @PositiveOrZero
    @Digits(integer = 12, fraction = 2)
    BigDecimal budget,
    boolean critical
  ) {}

  record Nomination(
    @Positive long candidate,
    @NotNull
    @Pattern(regexp = "Ready now|Developing|Long term")
    String readiness
  ) {}

  Map<String, Object> planning() {
    long actor = access.id();
    allow(allowed(actor, STAFF));
    boolean admin = allowed(actor, PRIVATE);
    return Map.of(
      "admin",
      admin,
      "today",
      today(),
      "currency",
      org.settings().currency(),
      "targets",
      db.queryForList(
        """
        select t.id,t.department,t.title,t.horizon,t.seats,t.budget,t.currency,t.critical,
        (select count(*) from employees e where e.department=t.department and lower(e.title)=lower(t.title) and e.active and e.joined<=t.horizon and not exists(select 1 from departures x where x.employee=e.id and x.cutoff is not null and x.last_day<t.horizon)) as projected
        from staffing_targets t order by t.horizon,t.department,t.title
        """
      ),
      "skills",
      db.queryForList(
        "select distinct e.name,e.id,c.skill from employees e join enrollments a on a.learner=e.id join courses c on c.id=a.course_id where e.active and a.completed is not null order by e.name"
      ),
      "succession",
      admin
        ? db.queryForList(
            "select s.position_id,s.readiness,e.name from successors s join employees e on e.id=s.candidate where s.author=?",
            actor
          )
        : List.of()
    );
  }

  UUID target(Target t) {
    write(STAFF);
    require(
      !t.horizon.isBefore(today()) &&
        exists("select 1 from departments where name=?", t.department),
      "Check date and department"
    );
    UUID id = UUID.randomUUID();
    db.update(
      "insert into staffing_targets(id,department,title,horizon,seats,budget,currency,critical) values(?,?,?,?,?,?,?,?)",
      id,
      t.department,
      t.title.strip(),
      t.horizon,
      t.seats,
      t.budget,
      org.settings().currency(),
      t.critical
    );
    access.log("Created staffing target " + id);
    return id;
  }

  void nominate(UUID id, Nomination n) {
    long actor = write(PRIVATE);
    allow(
      actor != n.candidate &&
        exists("select 1 from employees where id=? and active", n.candidate)
    );
    require(
      exists("select 1 from staffing_targets where id=? and critical", id),
      "Select a critical role"
    );
    db.update(
      "insert into successors(id,author,position_id,candidate,readiness) values(?,?,?,?,?)",
      UUID.randomUUID(),
      actor,
      id,
      n.candidate,
      n.readiness
    );
    access.log("Updated private planning record");
  }
}
