package com.peoplecore.time;

import static com.peoplecore.identity.Access.require;

import com.peoplecore.identity.Access;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@Transactional
class TimeOffice {

  final Access a;
  final JdbcTemplate db;

  TimeOffice(Access a, JdbcTemplate db) {
    this.a = a;
    this.db = db;
  }

  @PostMapping("/attendance/check-in")
  void arrive() {
    var now = LocalDateTime.now();
    db.update(
      "insert into attendance(employee,work_day,arrival) values(?,?,?)",
      a.id(),
      now.toLocalDate(),
      now
    );
  }

  @PostMapping("/attendance/check-out")
  void depart() {
    var now = LocalDateTime.now();
    require(
      db.update(
        "update attendance set departure=? where employee=? and work_day=? and departure is null",
        now,
        a.id(),
        now.toLocalDate()
      ) == 1,
      "No active shift"
    );
  }

  record Request(
    @NotNull @Pattern(regexp = "Casual|Sick|Earned") String kind,
    @NotNull LocalDate starts,
    @NotNull LocalDate ends,
    @NotBlank @Size(max = 400) String reason
  ) {}

  @PostMapping("/leaves")
  void request(@Valid @RequestBody Request r) {
    long id = a.id();
    int year = r.starts.getYear(),
      current = LocalDate.now().getYear();
    require(
      !r.ends.isBefore(r.starts) &&
        year == r.ends.getYear() &&
        (year == current || year == current + 1),
      "Choose dates in the same year, this year or next"
    );
    long days = r.starts
      .datesUntil(r.ends.plusDays(1))
      .filter(d -> d.getDayOfWeek().getValue() < 6)
      .count();
    require(days > 0, "Select at least one weekday");
    db.queryForObject(
      "select id from employees where id=? for update",
      Long.class,
      id
    );
    require(
      db.queryForObject(
        "select count(*) from leaves where employee=? and status in ('Pending','Approved') and starts<=? and ends>=?",
        Integer.class,
        id,
        r.ends,
        r.starts
      ) == 0,
      "Overlapping leave request"
    );
    int used = db.queryForObject(
      "select coalesce(sum(days),0) from leaves where employee=? and kind=? and starts between ? and ? and status in ('Pending','Approved')",
      Integer.class,
      id,
      r.kind,
      r.starts.withDayOfYear(1),
      r.starts.withMonth(12).withDayOfMonth(31)
    );
    require(
      days + used <= (r.kind.equals("Earned") ? 18 : 10),
      "Insufficient leave balance"
    );
    db.update(
      "insert into leaves(employee,kind,starts,ends,days,reason) values(?,?,?,?,?,?)",
      id,
      r.kind,
      r.starts,
      r.ends,
      days,
      r.reason
    );
    a.log("Requested " + r.kind + " leave");
  }

  @PatchMapping("/leaves/{id}/{decision}")
  void decide(@PathVariable long id, @PathVariable String decision) {
    long actor = a.id();
    if (decision.equals("cancel")) {
      require(
        db.update(
          "update leaves set status='Cancelled' where id=? and employee=? and status='Pending'",
          id,
          actor
        ) == 1,
        "Cancellation unavailable"
      );
    } else {
      require(
        decision.equals("approve") || decision.equals("reject"),
        "Invalid decision"
      );
      require(
        db.update(
          """
          update leaves set status=? where id=? and employee<>? and status='Pending'
          and exists(select 1 from employees m join employees e on e.id=leaves.employee
          where m.id=? and (m.access_role in ('ADMIN','HR') or (m.access_role='MANAGER' and m.department=e.department)))
          """,
          decision.equals("approve") ? "Approved" : "Rejected",
          id,
          actor,
          actor
        ) == 1,
        "Already processed or outside your team"
      );
    }
    a.log(decision + " leave #" + id);
  }
}
