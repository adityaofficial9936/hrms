package com.peoplecore.time;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.*;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@Transactional
@RequestMapping("/api/v1/attendance")
class TimeApi {

  final Schedule s;
  final Timekeeping clock;

  TimeApi(Schedule s, Timekeeping clock) {
    this.s = s;
    this.clock = clock;
  }

  record Punch(boolean remote) {}

  @PostMapping("/{command:check-in|check-out|pause|resume}")
  void punch(
    @PathVariable String command,
    @RequestBody(required = false) Punch punch,
    jakarta.servlet.http.HttpServletRequest request
  ) {
    clock.punch(
      command,
      punch != null && punch.remote,
      request.getRemoteAddr()
    );
  }

  @PostMapping("/events")
  void event(@Valid @RequestBody Schedule.Event event) {
    s.event(event);
  }

  @PostMapping("/roster")
  int allocate(@Valid @RequestBody Schedule.Allocation input) {
    return s.allocate(input);
  }

  @PostMapping("/requests")
  void request(@Valid @RequestBody Timekeeping.Change input) {
    clock.request(input);
  }

  @PostMapping("/requests/{id}/{action:approve|reject}")
  void decide(@PathVariable UUID id, @PathVariable String action) {
    clock.decide(id, action.equals("approve"));
  }

  record Close(@NotNull LocalDate through) {}

  @PostMapping("/close")
  void close(@Valid @RequestBody Close input) {
    s.close(input.through);
  }

  @GetMapping
  @Transactional
  Map<String, Object> view(@RequestParam(required = false) LocalDate from) {
    long id = s.a.id();
    var db = s.db;
    var result = new HashMap<String, Object>();
    var zone = s.zone();
    var today = LocalDate.now(zone);
    if (from == null) from = today.minusDays(14);
    LocalDate until = from.plusDays(34);
    result.put("today", today);
    result.put("from", from);
    result.put("until", until);
    result.put("cutoff", s.cutoff());
    result.put("zone", zone);
    String scope =
      " join employees e on e.id=r.employee join employees m on m.id=? where (m.access_role in ('ADMIN','HR') or (m.access_role='MANAGER' and m.department=e.department) or e.id=m.id) ";
    result.put(
      "events",
      db.queryForList(
        "select title,event_day,office,category,annual from calendar_dates where event_day between ? and ? or (annual and event_day<=?) order by event_day",
        from,
        until,
        until
      )
    );
    result.put(
      "roster",
      db.queryForList(
        "select e.name,r.employee,r.work_day,r.starts,r.ends,r.zone,r.grace,r.break_min,r.flexible,r.revision from roster r " +
          scope +
          " and r.work_day between ? and ? and " +
          Schedule.active +
          " order by r.work_day,e.name",
        id,
        from,
        until
      )
    );
    result.put(
      "days",
      db.queryForList(
        "select e.name,r.* from attendance r " +
          scope +
          " and r.work_day between ? and ? order by r.work_day desc,e.name",
        id,
        from,
        until
      )
    );
    result.put(
      "sessions",
      db.queryForList(
        "select e.name,r.employee,r.work_day,r.started,r.finished,r.zone,r.mode_name,r.break_ms from clock_sessions r " +
          scope +
          " and r.work_day between ? and ? order by started desc",
        id,
        from,
        until
      )
    );
    result.put(
      "current",
      db.queryForList(
        "select a.work_day,a.arrival,c.paused from attendance a left join clock_sessions c on c.open_for=a.employee and c.work_day=a.work_day where a.employee=? and a.departure is null order by a.work_day desc",
        id
      )
    );
    result.put(
      "requests",
      db.queryForList(
        "select e.name,r.id,r.employee,r.category,r.work_day,r.starts,r.ends,r.zone,r.state,r.reason from time_changes r " +
          scope +
          " and (r.state='Pending' or r.work_day between ? and ?) order by r.created desc",
        id,
        from,
        until
      )
    );
    return result;
  }
}
