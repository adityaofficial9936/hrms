package com.peoplecore.analytics;

import static com.peoplecore.identity.Access.require;
import static org.springframework.http.HttpStatus.FORBIDDEN;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.peoplecore.identity.Access;
import com.peoplecore.organization.Organization;
import jakarta.validation.constraints.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(isolation = Isolation.REPEATABLE_READ)
class Analytics {

  private final Access access;
  private final Organization org;
  private final JdbcTemplate db;
  private final Metrics metrics;
  private final ObjectMapper mapper;

  private final com.peoplecore.platform.Entitlements limits;

  Analytics(
    com.peoplecore.platform.Entitlements limits,
    Access access,
    Organization org,
    JdbcTemplate db,
    Metrics metrics,
    ObjectMapper mapper
  ) {
    this.limits = limits;
    this.access = access;
    this.org = org;
    this.db = db;
    this.metrics = metrics;
    this.mapper = mapper;
  }

  record Filter(
    @NotNull LocalDate start,
    @NotNull LocalDate end,
    @Size(max = 80) String department,
    @Size(max = 100) String office
  ) {}

  record Schedule(@NotNull Boolean enabled) {}

  record Snapshot(
    UUID id,
    Filter filter,
    OffsetDateTime created,
    OffsetDateTime expires,
    List<Metrics.Line> lines
  ) {}

  private record Viewer(long id, boolean admin) {}

  private Viewer viewer(boolean export) {
    long id = access.id();
    String role = db.queryForObject(
      "select access_role from employees where id=? and active",
      String.class,
      id
    );
    boolean admin =
      "ADMIN".equals(role) &&
      (!access.shared() ||
        access
          .grant()
          .permissions()
          .containsAll(Set.of("analytics.export", "payroll.generate")));
    if (
      !(admin || "HR".equals(role)) ||
      (export && !admin) ||
      (access.shared() &&
        !access.grant().permissions().contains("analytics.view"))
    ) throw new ResponseStatusException(FORBIDDEN);
    return new Viewer(id, admin);
  }

  private ZoneId zone() {
    return ZoneId.of(org.settings().zone());
  }

  Map<String, Object> board() {
    var v = viewer(false);
    return Map.of(
      "admin",
      v.admin,
      "today",
      LocalDate.now(zone()),
      "zone",
      zone().getId(),
      "offices",
      db.queryForList(
        "select distinct office from employees where office is not null and office<>'' order by office",
        String.class
      ),
      "history",
      db.queryForList(
        "select id,period_start,period_end,department,office,created,expires,delivery_day from report_snapshots where owner_id=? and payroll=? and expires>current_timestamp order by created desc limit 30",
        v.id,
        v.admin
      ),
      "scheduled",
      v.admin &&
        Boolean.TRUE.equals(
          db.queryForObject(
            "select exists(select 1 from report_subscriptions where owner_id=? and enabled)",
            Boolean.class,
            v.id
          )
        )
    );
  }

  Snapshot generate(Filter f) {
    var v = viewer(false);
    require(!limits.expired(), "Renew before generating new reports");
    require(
      !f.end.isAfter(LocalDate.now(zone())) &&
        !f.start.isAfter(f.end) &&
        f.start.getYear() >= 1900 &&
        ChronoUnit.DAYS.between(f.start, f.end) <= 365,
      "Select up to 366 days through today"
    );
    if (f.department != null) require(
      db.queryForObject(
        "select count(*) from departments where name=?",
        Integer.class,
        f.department
      ) > 0,
      "Unknown department"
    );
    if (f.office != null) require(
      db.queryForObject(
        "select count(*) from employees where office=?",
        Integer.class,
        f.office
      ) > 0,
      "Unknown office"
    );
    var s = capture(v.id, v.admin, f, null);
    access.log("Generated analytics " + s.id);
    return s;
  }

  Snapshot capture(long owner, boolean admin, Filter f, LocalDate delivery) {
    var now = OffsetDateTime.now(ZoneOffset.UTC);
    var s = new Snapshot(
      UUID.randomUUID(),
      f,
      now,
      now.plusDays(7),
      metrics.calculate(f, zone(), admin)
    );
    try {
      db.update(
        "insert into report_snapshots(id,owner_id,period_start,period_end,department,office,payroll,payload,created,expires,delivery_day) values(?,?,?,?,?,?,?,?,?,?,?)",
        s.id,
        owner,
        f.start,
        f.end,
        f.department,
        f.office,
        admin,
        mapper.writeValueAsString(s),
        now,
        s.expires,
        delivery
      );
    } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
      throw new IllegalStateException("Report serialization failed");
    }
    return s;
  }

  Snapshot read(UUID id, boolean export) {
    var v = viewer(export);
    var rows = db.queryForList(
      "select payload from report_snapshots where id=? and owner_id=? and payroll=? and expires>current_timestamp",
      String.class,
      id,
      v.id,
      v.admin
    );
    if (rows.isEmpty()) throw new ResponseStatusException(FORBIDDEN);
    access.log((export ? "Exported" : "Opened") + " analytics " + id);
    try {
      return mapper.readValue(rows.getFirst(), Snapshot.class);
    } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
      throw new IllegalStateException("Report unavailable");
    }
  }

  @Transactional
  void schedule(Schedule s) {
    var v = viewer(true);
    org.lock();
    require(
      !s.enabled || limits.daily(),
      "Daily reports require an enabled Plus plan"
    );
    LocalDate due = LocalDate.now(zone()).plusDays(1);
    if (
      db.update(
        "update report_subscriptions set enabled=?,due=? where owner_id=?",
        s.enabled,
        due,
        v.id
      ) == 0
    ) db.update(
      "insert into report_subscriptions(id,owner_id,due,enabled) values(?,?,?,?)",
      UUID.randomUUID(),
      v.id,
      due,
      s.enabled
    );
    access.log("Updated analytics schedule");
  }
}
