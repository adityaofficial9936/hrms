package com.peoplecore.time;

import static com.peoplecore.identity.Access.require;
import static org.springframework.http.HttpStatus.FORBIDDEN;

import com.peoplecore.identity.Access;
import com.peoplecore.organization.Organization;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class Schedule {

  final Access a;
  final JdbcTemplate db;
  final Organization org;

  Schedule(Access a, JdbcTemplate db, Organization org) {
    this.a = a;
    this.db = db;
    this.org = org;
  }

  record Event(
    @NotBlank @Size(max = 100) String title,
    @NotNull LocalDate day,
    @NotNull @Size(max = 100) String office,
    @NotNull
    @Pattern(regexp = "Holiday|Optional|Restricted|Event")
    String category,
    boolean annual
  ) {}

  record Allocation(
    @NotEmpty @Size(max = 100) List<@NotNull Long> employees,
    @NotNull LocalDate from,
    @NotNull LocalDate through,
    @NotNull LocalTime start,
    @NotNull LocalTime end,
    @Min(0) @Max(180) int grace,
    @Min(0) @Max(360) int rest,
    boolean flexible,
    boolean includeOff
  ) {}

  record Shift(
    int revision,
    ZoneId zone,
    Instant start,
    Instant end,
    int grace,
    int rest,
    boolean flexible
  ) {
    long target() {
      return Duration.between(start, end).toMinutes() - rest;
    }
  }

  static Instant resolve(LocalDateTime local, ZoneId zone) {
    var offsets = zone.getRules().getValidOffsets(local);
    require(
      offsets.size() == 1,
      "Choose an unambiguous local time outside the clock change"
    );
    return local.toInstant(offsets.getFirst());
  }

  static Shift shift(
    LocalDate day,
    LocalTime start,
    LocalTime end,
    ZoneId zone,
    int grace,
    int rest,
    boolean flexible
  ) {
    require(!start.equals(end), "Start and end must differ");
    var s = new Shift(
      0,
      zone,
      resolve(day.atTime(start), zone),
      resolve((end.isBefore(start) ? day.plusDays(1) : day).atTime(end), zone),
      grace,
      rest,
      flexible
    );
    require(s.target() > 0, "Break must be shorter than shift");
    return s;
  }

  static OffsetDateTime utc(Instant i) {
    return i.atOffset(ZoneOffset.UTC);
  }

  static String active =
    " not exists(select 1 from roster newer where newer.employee=r.employee and newer.work_day=r.work_day and newer.revision>r.revision) ";

  Optional<Shift> assigned(long employee, LocalDate day) {
    return db
      .query(
        "select * from roster r where employee=? and work_day=? order by revision desc limit 1",
        (r, i) ->
          new Shift(
            r.getInt("revision"),
            ZoneId.of(r.getString("zone")),
            r.getTimestamp("starts").toInstant(),
            r.getTimestamp("ends").toInstant(),
            r.getInt("grace"),
            r.getInt("break_min"),
            r.getBoolean("flexible")
          ),
        employee,
        day
      )
      .stream()
      .findFirst();
  }

  ZoneId zone() {
    return ZoneId.of(org.settings().zone());
  }

  LocalDate cutoff() {
    return db.queryForObject(
      "select max(through_day) from time_cutoffs",
      LocalDate.class
    );
  }

  void unlocked(LocalDate day) {
    LocalDate lock = cutoff();
    require(
      lock == null || day.isAfter(lock),
      "Attendance closed through " + lock
    );
  }

  boolean any(String sql, Object... args) {
    return db.queryForObject("select exists(" + sql + ")", Boolean.class, args);
  }

  long writer(boolean staff) {
    long id = a.id();
    if (
      staff &&
      (!any(
        "select 1 from employees where id=? and access_role in ('HR','ADMIN')",
        id
      ) ||
        (a.shared() && !a.grant().permissions().contains("people.write")))
    ) throw new ResponseStatusException(FORBIDDEN);
    org.lock();
    return id;
  }

  void event(Event e) {
    writer(true);
    require(
      e.office.isEmpty() ||
        any("select 1 from org_items where kind='Office' and name=?", e.office),
      "Choose a company office"
    );
    db.update(
      "insert into calendar_dates(id,title,event_day,office,category,annual) values(?,?,?,?,?,?)",
      UUID.randomUUID(),
      e.title.trim(),
      e.day,
      e.office,
      e.category,
      e.annual
    );
    a.log("Published calendar date " + e.day);
  }

  boolean holiday(LocalDate day, String office) {
    return (
      any(
        "select 1 from org_items where kind='Holiday' and details=?",
        day.toString()
      ) ||
      any(
        "select 1 from calendar_dates where category='Holiday' and (office='' or office=?) and (event_day=? or (annual and event_day<=? and extract(month from event_day)=? and extract(day from event_day)=?))",
        office,
        day,
        day,
        day.getMonthValue(),
        day.getDayOfMonth()
      )
    );
  }

  void publish(long emp, LocalDate day, Shift s, int previous) {
    unlocked(day);
    require(
      !any(
        "select 1 from attendance where employee=? and work_day=?",
        emp,
        day
      ),
      "Attendance already exists for " + day
    );
    require(
      !any(
        "select 1 from roster r where employee=? and work_day<>? and starts<? and ends>? and " +
          active,
        emp,
        day,
        utc(s.end),
        utc(s.start)
      ),
      "Overlapping shift on " + day
    );
    db.update(
      "insert into roster(id,employee,work_day,revision,zone,starts,ends,grace,break_min,flexible) values(?,?,?,?,?,?,?,?,?,?)",
      UUID.randomUUID(),
      emp,
      day,
      previous + 1,
      s.zone.getId(),
      utc(s.start),
      utc(s.end),
      s.grace,
      s.rest,
      s.flexible
    );
  }

  int allocate(Allocation b) {
    writer(true);
    require(
      !b.through.isBefore(b.from) && !b.through.isAfter(b.from.plusDays(30)),
      "Choose up to 31 days"
    );
    var settings = org.settings();
    var zone = ZoneId.of(settings.zone());
    int count = 0;
    for (long emp : new LinkedHashSet<>(b.employees)) {
      var offices = db.queryForList(
        "select coalesce(office,'') from employees where active and id=?",
        String.class,
        emp
      );
      require(
        !offices.isEmpty(),
        "Invalid employee at position " + (b.employees.indexOf(emp) + 1)
      );
      for (var day : b.from.datesUntil(b.through.plusDays(1)).toList()) {
        if (
          !b.includeOff &&
          (!settings.working_days().contains(day.getDayOfWeek().getValue()) ||
            holiday(day, offices.getFirst()))
        ) continue;
        var s = shift(day, b.start, b.end, zone, b.grace, b.rest, b.flexible);
        var old = assigned(emp, day);
        if (old.isPresent()) {
          var o = old.get();
          require(
            o.start.equals(s.start) &&
              o.end.equals(s.end) &&
              o.grace == s.grace &&
              o.rest == s.rest &&
              o.flexible == s.flexible,
            "Already assigned on " + day + ". Request a shift change."
          );
        } else publish(emp, day, s, 0);
        count++;
      }
    }
    require(count > 0, "All selected days are off");
    a.log("Published roster for " + count + " employee days");
    return count;
  }

  void close(LocalDate day) {
    long actor = writer(true);
    require(
      any("select 1 from employees where id=? and access_role='ADMIN'", actor),
      "Only administrators can close attendance"
    );
    require(day.isBefore(LocalDate.now(zone())), "Close completed days only");
    unlocked(day);
    require(
      !any(
        "select 1 from attendance where work_day<=? and departure is null",
        day
      ) &&
        !any(
          "select 1 from time_changes where state='Pending' and work_day<=?",
          day
        ),
      "Resolve open punches and pending requests first"
    );
    db.update(
      "insert into time_cutoffs(id,through_day,author) values(?,?,?)",
      UUID.randomUUID(),
      day,
      actor
    );
    a.log("Closed attendance through " + day);
  }
}
