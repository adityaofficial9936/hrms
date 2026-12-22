package com.peoplecore.platform;

import static com.peoplecore.identity.Access.require;

import com.peoplecore.organization.Organization;
import java.math.BigDecimal;
import java.time.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class Entitlements {

  private final Organization org;
  private final JdbcTemplate db;

  Entitlements(Organization org, JdbcTemplate db) {
    this.org = org;
    this.db = db;
  }

  enum Tier {
    Core(100, 500, "5.00"),
    Plus(1000, 5000, "9.00");

    final int seats, files;
    final BigDecimal price;

    Tier(int seats, int files, String price) {
      this.seats = seats;
      this.files = files;
      this.price = new BigDecimal(price);
    }
  }

  record Plan(
    Tier tier,
    boolean trial,
    LocalDate validUntil,
    LocalDate graceUntil,
    boolean dailyReports,
    int revision
  ) {}

  record Usage(int employees, int documents) {}

  LocalDate today() {
    return LocalDate.now(ZoneId.of(org.settings().zone()));
  }

  Plan current() {
    return db
      .query("select * from subscriptions", (rs, i) ->
        new Plan(
          Tier.valueOf(rs.getString("tier")),
          rs.getBoolean("trial"),
          rs.getObject("valid_until", LocalDate.class),
          rs.getObject("grace_until", LocalDate.class),
          rs.getBoolean("daily_reports"),
          rs.getInt("revision")
        )
      )
      .stream()
      .findFirst()
      .orElse(null);
  }

  Usage usage() {
    return db.queryForObject(
      "select (select count(*) from employees where active),(select count(*) from private_documents)",
      (rs, i) -> new Usage(rs.getInt(1), rs.getInt(2))
    );
  }

  boolean overdue(Plan p) {
    return p != null && today().isAfter(p.graceUntil);
  }

  public boolean expired() {
    return overdue(current());
  }

  public boolean daily() {
    var p = current();
    return p == null || (!overdue(p) && p.tier == Tier.Plus && p.dailyReports);
  }

  public void employee() {
    org.lock();
    var plan = current();
    if (plan == null) return;
    require(
      !overdue(plan),
      "Subscription grace ended. Renew before adding employees."
    );
    require(usage().employees < plan.tier.seats, "Employee limit reached");
  }

  public void file() {
    org.lock();
    var plan = current();
    require(
      plan == null || usage().documents < plan.tier.files,
      "Document version limit reached"
    );
  }
}
