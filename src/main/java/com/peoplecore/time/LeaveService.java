package com.peoplecore.time;

import static com.peoplecore.identity.Access.require;

import com.peoplecore.workflow.Notifications;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class LeaveService {

  static final int DAY = 480;
  static final String KIND = "[A-Za-z][A-Za-z -]{0,19}";
  final Schedule s;
  final JdbcTemplate db;
  final Notifications notices;

  LeaveService(Schedule s, JdbcTemplate db, Notifications notices) {
    this.s = s;
    this.db = db;
    this.notices = notices;
  }

  record Rule(
    @NotBlank @Pattern(regexp = KIND) String kind,
    @NotNull LocalDate effective,
    @Min(0) @Max(366) int allowance,
    @Min(0) @Max(366) int carry,
    boolean monthly,
    boolean probationAllowed,
    boolean sandwich,
    boolean twoStep
  ) {}

  record Policy(
    UUID id,
    String kind,
    LocalDate effective,
    int allowance,
    int carry,
    boolean monthly,
    boolean probationAllowed,
    boolean sandwich,
    boolean twoStep
  ) {}

  record Credit(
    @NotNull UUID id,
    @Positive long employee,
    @NotBlank @Pattern(regexp = KIND) String kind,
    @Min(1) @Max(366) int days
  ) {}

  record Request(
    @NotBlank @Pattern(regexp = KIND) String kind,
    @NotNull LocalDate starts,
    @NotNull LocalDate ends,
    @NotBlank @Size(max = 400) String reason,
    @Min(1) @Max(8) Integer hours
  ) {}

  record Delegate(@Positive long employee, @NotNull LocalDate until) {}

  record Balance(
    String kind,
    int year,
    int accrued,
    int carried,
    int credits,
    int reserved,
    int used,
    int available
  ) {}

  LocalDate today() {
    return LocalDate.now(s.zone());
  }

  List<Policy> policies() {
    var list = new ArrayList<Policy>();
    for (String kind : List.of("Casual", "Sick", "Earned"))
      list.add(
        new Policy(
          null,
          kind,
          LocalDate.of(1900, 1, 1),
          kind.equals("Earned") ? 18 : 10,
          0,
          false,
          true,
          false,
          false
        )
      );
    list.addAll(
      db.query("select * from leave_policies order by effective,kind", (r, i) ->
        new Policy(
          r.getObject("id", UUID.class),
          r.getString("kind"),
          r.getObject("effective", LocalDate.class),
          r.getInt("allowance"),
          r.getInt("carry"),
          r.getBoolean("monthly"),
          r.getBoolean("probation_allowed"),
          r.getBoolean("sandwich"),
          r.getBoolean("two_step")
        )
      )
    );
    return list;
  }

  static Policy at(List<Policy> list, String kind, LocalDate day) {
    Policy result = null;
    for (var p : list)
      if (p.kind.equals(kind) && !p.effective.isAfter(day)) result = p;
    return result;
  }

  void publish(Rule r) {
    long actor = s.writer(true);
    var now = today();
    require(
      !r.effective.isBefore(now) && r.effective.getYear() <= now.getYear() + 1,
      "Publish for today or a future date through next year"
    );
    var list = policies();
    require(
      r.kind.equals(r.kind.trim()) &&
        list
          .stream()
          .noneMatch(
            p -> p.kind.equalsIgnoreCase(r.kind) && !p.kind.equals(r.kind)
          ),
      "Use the existing spelling or a distinct type"
    );
    Policy old = at(list, r.kind, r.effective);
    require(
      list
        .stream()
        .noneMatch(
          p -> p.kind.equals(r.kind) && !p.effective.isBefore(r.effective)
        ),
      "Publish after the latest version"
    );
    if (old != null) {
      require(
        !old.monthly || r.effective.getDayOfYear() == 1,
        "Revise monthly accrual at the start of a year"
      );
      boolean cleanYear =
        r.effective.getDayOfYear() == 1 &&
        !s.any(
          "select 1 from leaves where kind=? and starts>=? and status in ('Pending','Approved')",
          r.kind,
          r.effective
        );
      require(
        cleanYear ||
          (old.allowance <= r.allowance &&
            old.carry <= r.carry &&
            old.monthly == r.monthly),
        "Reductions or accrual changes need an unbooked January 1"
      );
    }
    db.update(
      "insert into leave_policies(id,kind,effective,allowance,carry,monthly,probation_allowed,sandwich,two_step,author) values(?,?,?,?,?,?,?,?,?,?)",
      UUID.randomUUID(),
      r.kind,
      r.effective,
      r.allowance,
      r.carry,
      r.monthly,
      r.probationAllowed,
      r.sandwich,
      r.twoStep,
      actor
    );
    s.a.log("Published leave policy effective " + r.effective);
  }

  void credit(Credit c) {
    long actor = s.writer(true);
    int year = today().getYear();
    require(
      actor != c.employee &&
        s.any("select 1 from employees where id=? and active", c.employee),
      "Choose another active employee"
    );
    require(
      at(policies(), c.kind, today()) != null,
      "Unknown or future leave type"
    );
    if (s.any("select 1 from leave_ledger where id=?", c.id)) {
      require(
        s.any(
          "select 1 from leave_ledger where id=? and employee=? and kind=? and actor=? and leave_year=? and delta_minutes=? and movement='Credit'",
          c.id,
          c.employee,
          c.kind,
          actor,
          year,
          c.days * DAY
        ),
        "Credit reference already used"
      );
      return;
    }
    post(c.id, c.employee, c.kind, year, null, actor, "Credit", c.days * DAY);
    s.a.log("Allocated leave credit " + c.id);
  }

  void post(
    UUID id,
    long employee,
    String kind,
    int year,
    Long request,
    long actor,
    String movement,
    int delta
  ) {
    db.update(
      "insert into leave_ledger(id,employee,kind,leave_year,request_id,actor,movement,delta_minutes) values(?,?,?,?,?,?,?,?)",
      id,
      employee,
      kind,
      year,
      request,
      actor,
      movement,
      delta
    );
  }

  static int earned(Policy p, LocalDate asOf, LocalDate joined) {
    if (!p.monthly) return p.allowance * DAY;
    int first = 1;
    if (p.effective.getYear() == asOf.getYear()) first =
      p.effective.getMonthValue();
    if (joined.getYear() == asOf.getYear()) first = Math.max(
      first,
      joined.getMonthValue()
    );
    return (
      (Math.max(0, asOf.getMonthValue() - first + 1) * p.allowance * DAY) / 12
    );
  }

  int sum(long emp, String kind, int year, String state) {
    return db.queryForObject(
      "select coalesce(sum(coalesce(duration_minutes,days*480)),0) from leaves where employee=? and kind=? and starts between ? and ? and status=?",
      Integer.class,
      emp,
      kind,
      LocalDate.of(year, 1, 1),
      LocalDate.of(year, 12, 31),
      state
    );
  }

  Balance balance(
    long emp,
    List<Policy> rules,
    Policy p,
    int year,
    LocalDate now
  ) {
    LocalDate joined = db.queryForObject(
      "select joined from employees where id=?",
      LocalDate.class,
      emp
    );
    int reserved = sum(emp, p.kind, year, "Pending"),
      used = sum(emp, p.kind, year, "Approved");
    int credits = db.queryForObject(
      "select coalesce(sum(delta_minutes),0) from leave_ledger where employee=? and kind=? and leave_year=? and movement='Credit'",
      Integer.class,
      emp,
      p.kind,
      year
    );
    int accrued =
      year > now.getYear() && p.monthly ? 0 : earned(p, now, joined);
    var end = LocalDate.of(year - 1, 12, 31);
    Policy prior = at(rules, p.kind, end);
    int carried = 0;
    if (
      year == now.getYear() &&
      prior != null &&
      p.carry > 0 &&
      !joined.isAfter(end)
    ) {
      int unused =
        earned(prior, end, joined) -
        sum(emp, p.kind, year - 1, "Pending") -
        sum(emp, p.kind, year - 1, "Approved");
      carried = Math.min(p.carry * DAY, Math.max(0, unused));
    }
    int net = db.queryForObject(
      "select coalesce(sum(delta_minutes),0) from leave_ledger where employee=? and kind=? and leave_year=?",
      Integer.class,
      emp,
      p.kind,
      year
    );
    int opening = db.queryForObject(
      "select coalesce(sum(days*480),0) from leaves where duration_minutes is null and employee=? and kind=? and starts between ? and ? and status in ('Pending','Approved')",
      Integer.class,
      emp,
      p.kind,
      LocalDate.of(year, 1, 1),
      LocalDate.of(year, 12, 31)
    );
    require(
      net - opening == credits - reserved - used,
      "Leave ledger needs reconciliation"
    );
    return new Balance(
      p.kind,
      year,
      accrued,
      carried,
      credits,
      reserved,
      used,
      accrued + carried + net - opening
    );
  }

  @Transactional(
    isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ
  )
  Map<String, Object> account() {
    long emp = s.a.id();
    var now = today();
    var rules = policies();
    var balances = new ArrayList<Balance>();
    for (String kind : rules.stream().map(Policy::kind).distinct().toList()) {
      Policy p = at(rules, kind, now);
      if (p != null) balances.add(balance(emp, rules, p, now.getYear(), now));
    }
    var ledger = db.queryForList(
      "select kind,leave_year,request_id,movement,delta_minutes,created from leave_ledger where employee=? order by created desc,id",
      emp
    );
    var legacy = db.queryForList(
      "select id,kind,starts,days,status from leaves where employee=? and duration_minutes is null and status in ('Pending','Approved') order by starts desc",
      emp
    );
    return Map.of(
      "today",
      now,
      "rules",
      rules,
      "balances",
      balances,
      "ledger",
      ledger,
      "legacy",
      legacy
    );
  }

  void request(Request r) {
    long emp = s.writer(false);
    var now = today();
    int year = r.starts.getYear();
    require(
      !r.ends.isBefore(r.starts) &&
        r.ends.getYear() == year &&
        (year == now.getYear() || year == now.getYear() + 1),
      "Choose dates in the same year, this year or next"
    );
    var rules = policies();
    var p = at(rules, r.kind, r.starts);
    require(p != null, "No policy on the start date");
    var probation = db.queryForObject(
      "select probation_end from employees where id=?",
      LocalDate.class,
      emp
    );
    require(
      p.probationAllowed || probation == null || r.starts.isAfter(probation),
      "Not available during probation"
    );
    require(
      !s.any(
        "select 1 from leaves where employee=? and status in ('Pending','Approved') and starts<=? and ends>=?",
        emp,
        r.ends,
        r.starts
      ),
      "Overlapping leave request"
    );
    var office = db.queryForObject(
      "select coalesce(office,'') from employees where id=?",
      String.class,
      emp
    );
    var weekdays = s.org.settings().working_days();
    var assignments = new HashSet<>(
      db.queryForList(
        "select distinct work_day from roster where employee=? and work_day between ? and ?",
        LocalDate.class,
        emp,
        r.starts,
        r.ends
      )
    );
    var holidays = new HashSet<>(
      db.queryForList(
        "select details from org_items where kind='Holiday'",
        String.class
      )
    );
    db.query(
      "select event_day,annual from calendar_dates where category='Holiday' and (office='' or office=?) and event_day<=?",
      (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
        var event = rs.getObject("event_day", LocalDate.class);
        if (rs.getBoolean("annual")) {
          var recurring = MonthDay.from(event);
          if (recurring.isValidYear(year)) holidays.add(
            recurring.atYear(year).toString()
          );
        } else holidays.add(event.toString());
      },
      office,
      r.ends
    );
    var work = r.starts
      .datesUntil(r.ends.plusDays(1))
      .filter(
        day ->
          assignments.contains(day) ||
          (weekdays.contains(day.getDayOfWeek().getValue()) &&
            !holidays.contains(day.toString()))
      )
      .toList();
    require(!work.isEmpty(), "Choose at least one working day");
    int charged = p.sandwich
      ? (int) java.time.temporal.ChronoUnit.DAYS.between(
          work.getFirst(),
          work.getLast()
        ) + 1
      : work.size();
    require(
      r.hours == null || r.starts.equals(r.ends),
      "Partial leave requires one date"
    );
    int minutes = r.hours == null ? charged * DAY : r.hours * 60;
    require(
      balance(emp, rules, p, year, now).available >= minutes,
      "Insufficient leave balance"
    );
    if (p.twoStep) require(
      s.any(
        "select 1 from employees m join employees e on m.department=e.department where e.id=? and m.id<>e.id and m.active and m.access_role='MANAGER'",
        emp
      ) &&
        s.any(
          "select 1 from employees where id<>? and active and access_role in ('ADMIN','HR')",
          emp
        ),
      "Two-stage review needs a department manager and HR or admin"
    );
    db.update(
      "insert into leaves(employee,kind,starts,ends,days,reason,duration_minutes,policy_id,review_stage) values(?,?,?,?,?,?,?,?,?)",
      emp,
      p.kind,
      r.starts,
      r.ends,
      charged,
      r.reason.trim(),
      minutes,
      p.id,
      p.twoStep ? "Manager" : "Standard"
    );
    long id = db.queryForObject(
      "select id from leaves where employee=? and starts=? and status='Pending'",
      Long.class,
      emp,
      r.starts
    );
    post(UUID.randomUUID(), emp, p.kind, year, id, emp, "Reserved", -minutes);
    s.a.log("Submitted leave #" + id);
  }

  record Entry(
    long employee,
    String kind,
    LocalDate start,
    int minutes,
    String status,
    String stage,
    Long delegate,
    LocalDate until,
    Long first,
    boolean legacy
  ) {}

  Entry entry(long id) {
    var rows = db.query(
      "select * from leaves where id=? for update",
      (r, i) ->
        new Entry(
          r.getLong("employee"),
          r.getString("kind"),
          r.getObject("starts", LocalDate.class),
          r.getObject("duration_minutes") == null
            ? r.getInt("days") * DAY
            : r.getInt("duration_minutes"),
          r.getString("status"),
          r.getString("review_stage"),
          r.getObject("delegate_id", Long.class),
          r.getObject("delegated_until", LocalDate.class),
          r.getObject("first_reviewer", Long.class),
          r.getObject("duration_minutes") == null
        ),
      id
    );
    require(!rows.isEmpty(), "Request unavailable");
    return rows.getFirst();
  }

  boolean eligible(long actor, Entry e) {
    return (
      actor != e.employee &&
      !Objects.equals(e.first, actor) &&
      s.any(
        """
        select 1 from employees m join employees e on e.id=? where m.id=? and m.active and
        ((m.access_role in ('HR','ADMIN') and ?<>'Manager') or
        (m.access_role='MANAGER' and m.department=e.department and ?<>'HR'))
        """,
        e.employee,
        actor,
        e.stage,
        e.stage
      )
    );
  }

  void review(long actor, Entry e) {
    require(
      e.status.equals("Pending") &&
        eligible(actor, e) &&
        (!s.a.shared() || s.a.grant().permissions().contains("leave.decide")) &&
        (e.delegate == null || today().isAfter(e.until) || actor == e.delegate),
      "Already processed or outside your review scope"
    );
  }

  void delegate(long id, Delegate d) {
    long actor = s.writer(false);
    var e = entry(id);
    review(actor, e);
    require(
      e.delegate == null &&
        actor != d.employee &&
        eligible(d.employee, e) &&
        !d.until.isBefore(today()) &&
        d.until.isBefore(today().plusDays(31)),
      "Choose an eligible reviewer for up to 31 days"
    );
    db.update(
      "update leaves set delegate_id=?,delegated_until=? where id=?",
      d.employee,
      d.until,
      id
    );
    notices.notifyUser(
      d.employee,
      "leave-delegate:" + id + ":" + e.stage,
      "A leave request is waiting for your review."
    );
    s.a.log("Delegated leave #" + id + " to #" + d.employee);
  }

  void decide(long id, String action) {
    long actor = s.writer(false);
    Entry e = entry(id);
    String status;
    boolean advance = false;
    if (action.equals("cancel")) {
      require(
        actor == e.employee &&
          (e.status.equals("Pending") ||
            (e.status.equals("Approved") && today().isBefore(e.start))),
        "Only pending or future approved leave can be cancelled"
      );
      status = "Cancelled";
    } else {
      require(Set.of("approve", "reject").contains(action), "Unknown decision");
      review(actor, e);
      advance = action.equals("approve") && e.stage.equals("Manager");
      status = advance
        ? "Pending"
        : action.equals("approve")
          ? "Approved"
          : "Rejected";
    }
    String movement = advance ? "Manager approved" : status;
    int minutes =
      status.equals("Rejected") || status.equals("Cancelled") ? e.minutes : 0;
    if (e.legacy) {
      post(
        UUID.randomUUID(),
        e.employee,
        e.kind,
        e.start.getYear(),
        id,
        actor,
        "Opening reserve",
        -e.minutes
      );
      db.update(
        "update leaves set duration_minutes=? where id=?",
        e.minutes,
        id
      );
    }
    post(
      UUID.randomUUID(),
      e.employee,
      e.kind,
      e.start.getYear(),
      id,
      actor,
      movement,
      minutes
    );
    if (advance) db.update(
      "update leaves set review_stage='HR',first_reviewer=?,delegate_id=null,delegated_until=null where id=?",
      actor,
      id
    );
    else db.update(
      "update leaves set status=?,review_stage='Closed',delegate_id=null,delegated_until=null where id=?",
      status,
      id
    );
    notices.notifyUser(
      e.employee,
      "leave:" + id + ":" + movement,
      "Leave request #" + id + " · " + movement
    );
    s.a.log(movement + " leave #" + id);
  }
}
