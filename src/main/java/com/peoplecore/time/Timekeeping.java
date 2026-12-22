package com.peoplecore.time;

import static com.peoplecore.identity.Access.require;
import static com.peoplecore.time.Schedule.*;

import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class Timekeeping {

  final Schedule s;
  final JdbcTemplate db;
  final List<IpAddressMatcher> networks;

  Timekeeping(
    Schedule s,
    JdbcTemplate db,
    @org.springframework.beans.factory.annotation.Value(
      "${peoplecore.office-networks:}"
    ) String networks
  ) {
    this.s = s;
    this.db = db;
    this.networks = Arrays.stream(networks.split(","))
      .map(String::trim)
      .filter(n -> !n.isEmpty())
      .map(IpAddressMatcher::new)
      .toList();
  }

  record Open(
    UUID id,
    LocalDate day,
    Instant start,
    Instant paused,
    ZoneId zone
  ) {}

  Optional<Open> open(long emp) {
    return db
      .query(
        "select * from clock_sessions where open_for=?",
        (r, i) ->
          new Open(
            r.getObject("id", UUID.class),
            r.getObject("work_day", LocalDate.class),
            r.getTimestamp("started").toInstant(),
            r.getTimestamp("paused") == null
              ? null
              : r.getTimestamp("paused").toInstant(),
            ZoneId.of(r.getString("zone"))
          ),
        emp
      )
      .stream()
      .findFirst();
  }

  static Instant instant(Object value) {
    return value instanceof OffsetDateTime o
      ? o.toInstant()
      : ((java.sql.Timestamp) value).toInstant();
  }

  record Totals(
    long minutes,
    long late,
    long early,
    long extra,
    String credit
  ) {}

  static Totals calculate(
    Shift shift,
    Instant first,
    Instant last,
    long worked,
    boolean running
  ) {
    long target = shift.target();
    return new Totals(
      worked,
      shift.flexible()
        ? 0
        : Math.max(
            0,
            Duration.between(shift.start(), first).toMinutes() - shift.grace()
          ),
      running || shift.flexible()
        ? 0
        : Math.max(0, Duration.between(last, shift.end()).toMinutes()),
      Math.max(0, worked - target),
      running
        ? "Open"
        : worked >= target
          ? "Full"
          : worked * 2 >= target
            ? "Half"
            : "Short"
    );
  }

  void summarize(long emp, LocalDate day, ZoneId zone) {
    var rows = db.queryForList(
      "select started,finished,break_ms from clock_sessions where employee=? and work_day=? order by started",
      emp,
      day
    );
    Instant first = instant(rows.getFirst().get("started")),
      last = first;
    long ms = 0;
    boolean running = false;
    for (var r : rows) {
      if (r.get("finished") == null) {
        running = true;
        continue;
      }
      last = instant(r.get("finished"));
      ms +=
        Duration.between(instant(r.get("started")), last).toMillis() -
        ((Number) r.get("break_ms")).longValue();
    }
    Shift shift = s
      .assigned(emp, day)
      .orElseGet(() ->
        shift(day, LocalTime.of(9, 0), LocalTime.of(18, 0), zone, 30, 60, false)
      );
    var t = calculate(shift, first, last, ms / 60000, running);
    if (
      !s.any(
        "select 1 from attendance where employee=? and work_day=?",
        emp,
        day
      )
    ) db.update(
      "insert into attendance(employee,work_day,arrival,zone) values(?,?,?,?)",
      emp,
      day,
      first.atZone(zone).toLocalDateTime(),
      zone.getId()
    );
    db.update(
      "update attendance set arrival=?,departure=?,minutes_worked=?,late_min=?,early_min=?,extra_min=?,day_credit=? where employee=? and work_day=?",
      first.atZone(zone).toLocalDateTime(),
      running ? null : last.atZone(zone).toLocalDateTime(),
      t.minutes,
      t.late,
      t.early,
      t.extra,
      t.credit,
      emp,
      day
    );
  }

  void insert(
    long emp,
    LocalDate day,
    ZoneId zone,
    String mode,
    Instant start,
    Instant end
  ) {
    s.unlocked(day);
    require(
      !s.any(
        "select 1 from attendance where employee=? and work_day=? and (zone is null or zone<>?)",
        emp,
        day,
        zone.getId()
      ),
      "Existing record uses another time policy"
    );
    require(
      !s.any(
        "select 1 from clock_sessions where employee=? and (finished is null or finished>?) and started<?",
        emp,
        utc(start),
        utc(end == null ? start.plusSeconds(1) : end)
      ),
      "Overlapping session"
    );
    db.update(
      "insert into clock_sessions(id,employee,work_day,zone,mode_name,started,finished,open_for) values(?,?,?,?,?,?,?,?)",
      UUID.randomUUID(),
      emp,
      day,
      zone.getId(),
      mode,
      utc(start),
      end == null ? null : utc(end),
      end == null ? emp : null
    );
    summarize(emp, day, zone);
  }

  void punch(String command, boolean remote, String ip) {
    long emp = s.writer(false);
    var now = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
    var current = open(emp);
    if (command.equals("check-in")) {
      require(
        current.isEmpty() &&
          !s.any(
            "select 1 from attendance where employee=? and departure is null",
            emp
          ),
        "Already checked in"
      );
      require(
        remote ||
          networks.isEmpty() ||
          networks.stream().anyMatch(n -> n.matches(ip)),
        "Outside office network. Choose remote if applicable."
      );
      var zone = s.zone();
      var day = now.atZone(zone).toLocalDate();
      var matches = db.queryForList(
        "select work_day from roster r where employee=? and starts<=? and ends>? and " +
          active,
        LocalDate.class,
        emp,
        utc(now),
        utc(now)
      );
      if (!matches.isEmpty()) day = matches.getFirst();
      var assigned = s.assigned(emp, day);
      if (assigned.isPresent()) zone = assigned.get().zone();
      insert(emp, day, zone, remote ? "Remote" : "Office", now, null);
    } else if (command.equals("check-out") && current.isEmpty()) {
      var days = db.queryForList(
        "select work_day from attendance where employee=? and departure is null and zone is null order by work_day desc",
        LocalDate.class,
        emp
      );
      require(!days.isEmpty(), "No active session");
      s.unlocked(days.getFirst());
      require(
        db.update(
          "update attendance set departure=? where employee=? and work_day=? and arrival<=?",
          LocalDateTime.now(),
          emp,
          days.getFirst(),
          LocalDateTime.now()
        ) == 1,
        "Check arrival time"
      );
    } else {
      require(current.isPresent(), "No active session");
      var o = current.get();
      s.unlocked(o.day);
      switch (command) {
        case "pause" -> {
          require(o.paused == null, "Already on break");
          db.update(
            "update clock_sessions set paused=? where id=?",
            utc(now),
            o.id
          );
        }
        case "resume" -> {
          require(
            o.paused != null && !now.isBefore(o.paused),
            "No active break"
          );
          db.update(
            "update clock_sessions set break_ms=break_ms+?,paused=null where id=?",
            Duration.between(o.paused, now).toMillis(),
            o.id
          );
        }
        case "check-out" -> {
          require(o.paused == null, "End break before checkout");
          db.update(
            "update clock_sessions set finished=?,open_for=null where id=?",
            utc(now),
            o.id
          );
          summarize(emp, o.day, o.zone);
        }
        default -> require(false, "Unknown action");
      }
    }
    s.a.log("Attendance " + command);
  }

  record Change(
    @NotNull LocalDate day,
    @NotNull LocalDateTime start,
    @NotNull LocalDateTime end,
    @NotBlank @Size(max = 300) String reason,
    @NotNull @Pattern(regexp = "Shift|Manual|Checkout") String category
  ) {}

  void request(Change c) {
    long emp = s.writer(false);
    s.unlocked(c.day);
    var old = s.assigned(emp, c.day);
    var zone = old.map(Shift::zone).orElseGet(s::zone);
    Instant start = resolve(c.start, zone),
      end = resolve(c.end, zone);
    UUID session = null;
    if (c.category.equals("Checkout")) {
      var o = open(emp);
      require(
        o.isPresent() && o.get().day.equals(c.day) && o.get().paused == null,
        "Select an open session outside a break"
      );
      session = o.get().id;
      start = o.get().start;
      zone = o.get().zone;
      end = resolve(c.end, zone);
    } else require(
      c.start.toLocalDate().equals(c.day),
      "Start on the selected work day"
    );
    require(
      end.isAfter(start) && !end.isAfter(start.plus(Duration.ofHours(25))),
      "Choose a positive interval up to 25 hours"
    );
    if (c.category.equals("Shift")) require(
      old.isPresent() && start.isAfter(Instant.now()),
      "Choose a future assigned shift"
    );
    else require(
      !end.isAfter(Instant.now()),
      "Attendance cannot be in the future"
    );
    require(
      !s.any(
        "select 1 from time_changes where employee=? and work_day=? and state='Pending'",
        emp,
        c.day
      ),
      "Request already pending"
    );
    db.update(
      "insert into time_changes(id,employee,work_day,category,starts,ends,zone,session_id,reason,revision) values(?,?,?,?,?,?,?,?,?,?)",
      UUID.randomUUID(),
      emp,
      c.day,
      c.category,
      utc(start),
      utc(end),
      zone.getId(),
      session,
      c.reason.trim(),
      old.map(Shift::revision).orElse(0)
    );
    s.a.log("Requested " + c.category + " adjustment");
  }

  void decide(UUID id, boolean approve) {
    long actor = s.writer(false);
    var rows = db.queryForList(
      """
      select c.* from time_changes c join employees e on c.employee=e.id join employees m on m.id=?
      where c.id=? and c.state='Pending' and e.active and e.id<>m.id and
      (m.access_role in ('ADMIN','HR') or (m.access_role='MANAGER' and m.department=e.department))
      """,
      actor,
      id
    );
    require(
      !rows.isEmpty() &&
        (!s.a.shared() || s.a.grant().permissions().contains("time.decide")),
      "Already decided or outside your team"
    );
    var r = rows.getFirst();
    if (approve) {
      long emp = ((Number) r.get("employee")).longValue();
      LocalDate day = LocalDate.parse(r.get("work_day").toString());
      s.unlocked(day);
      Instant start = instant(r.get("starts")),
        end = instant(r.get("ends"));
      var zone = ZoneId.of(r.get("zone").toString());
      var old = s.assigned(emp, day);
      require(
        old.map(Shift::revision).orElse(0).equals(r.get("revision")),
        "Roster changed. Reject and resubmit."
      );
      switch (r.get("category").toString()) {
        case "Shift" -> {
          var o = old.orElseThrow();
          var next = new Shift(
            o.revision() + 1,
            zone,
            start,
            end,
            o.grace(),
            o.rest(),
            o.flexible()
          );
          require(
            start.isAfter(Instant.now()) && next.target() > 0,
            "Shift expired or too short"
          );
          s.publish(emp, day, next, o.revision());
        }
        case "Checkout" -> {
          require(
            db.update(
              "update clock_sessions set finished=?,open_for=null where id=? and open_for=? and paused is null and break_ms=0",
              utc(end),
              r.get("session_id"),
              emp
            ) == 1,
            "Session changed or contains breaks"
          );
          summarize(emp, day, zone);
        }
        case "Manual" -> insert(emp, day, zone, "Manual", start, end);
        default -> throw new IllegalStateException();
      }
    }
    db.update(
      "update time_changes set state=?,reviewer=? where id=?",
      approve ? "Approved" : "Rejected",
      actor,
      id
    );
    s.a.log((approve ? "Approved" : "Rejected") + " time request " + id);
  }
}
