package com.peoplecore.platform;

import static com.peoplecore.identity.Access.require;
import static org.springframework.http.HttpStatus.FORBIDDEN;

import com.peoplecore.identity.Access;
import com.peoplecore.organization.Organization;
import com.peoplecore.platform.Entitlements.*;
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
class SubscriptionService {

  private final Access access;
  private final Organization org;
  private final Entitlements limits;
  private final JdbcTemplate db;
  private final Notifications notices;

  SubscriptionService(
    Access access,
    Organization org,
    Entitlements limits,
    JdbcTemplate db,
    Notifications notices
  ) {
    this.access = access;
    this.org = org;
    this.limits = limits;
    this.db = db;
    this.notices = notices;
  }

  record Quote(@NotNull UUID id, @NotNull Tier tier) {}

  record Payment(
    @NotNull UUID eventId,
    @NotNull @Positive @Digits(integer = 14, fraction = 2) BigDecimal amount,
    @NotBlank @Size(max = 3) String currency
  ) {}

  record Flag(@NotNull Boolean enabled, @Positive int revision) {}

  record Ticket(
    @NotNull UUID id,
    @Positive long recipient,
    @NotBlank @Size(max = 120) String subject,
    @NotBlank @Size(max = 350) String purpose,
    @Min(1) @Max(60) int minutes
  ) {}

  record Resolution(@NotBlank @Size(max = 350) String note) {}

  private void allow(boolean ok) {
    if (!ok) throw new ResponseStatusException(FORBIDDEN);
  }

  private boolean exists(String sql, Object... args) {
    return db.queryForObject("select exists(" + sql + ")", Boolean.class, args);
  }

  private boolean admin(long actor) {
    return (
      (!access.shared() ||
        access.grant().permissions().contains("subscription.manage")) &&
      exists(
        "select 1 from employees where id=? and active and access_role='ADMIN'",
        actor
      )
    );
  }

  private long write() {
    long actor = access.id();
    allow(admin(actor));
    org.lock();
    return actor;
  }

  private Plan active() {
    var p = limits.current();
    require(p != null, "Start the sandbox first");
    return p;
  }

  private void fits(Tier tier, Usage u) {
    require(
      u.employees() <= tier.seats && u.documents() <= tier.files,
      "Current usage exceeds the plan limits"
    );
  }

  Map<String, Object> board() {
    long actor = access.id();
    boolean manage = admin(actor);
    var out = new HashMap<String, Object>();
    out.put("admin", manage);
    out.put(
      "tickets",
      db.queryForList(
        """
        select s.id,s.subject,s.purpose,s.expires,s.recipient,s.author,s.resolution,e.name,
        (not s.revoked and s.expires>current_timestamp) as available,s.revoked,
        (select count(*) from support_reads r where r.request_id=s.id) as reads
        from support_requests s join employees e on e.id=s.recipient where s.author=? or (s.recipient=? and not s.revoked and s.expires>current_timestamp) order by s.created desc
        """,
        actor,
        actor
      )
    );
    if (!manage) return out;
    var p = limits.current();
    var day = limits.today();
    out.put("plan", p);
    out.put("today", day);
    out.put("usage", limits.usage());
    out.put("daily", limits.daily());
    out.put(
      "status",
      p == null
        ? "Unmanaged"
        : limits.overdue(p)
          ? "Expired"
          : day.isAfter(p.validUntil())
            ? "Grace"
            : p.trial()
              ? "Trial"
              : "Active"
    );
    out.put(
      "tiers",
      Arrays.stream(Tier.values())
        .map(t ->
          Map.of(
            "name",
            t.name(),
            "seats",
            t.seats,
            "files",
            t.files,
            "price",
            t.price
          )
        )
        .toList()
    );
    out.put(
      "invoices",
      db.queryForList(
        """
        select i.id,i.issued,i.tier,i.seats,i.unit_price,i.amount,i.currency,i.state,i.starts,i.ends,b.id as event_id,b.recorded
        from billing_invoices i left join billing_events b on b.invoice=i.id order by i.issued desc,i.state
        """
      )
    );
    return out;
  }

  void trial() {
    write();
    require(limits.current() == null, "Trial already used");
    fits(Tier.Plus, limits.usage());
    var today = limits.today();
    db.update(
      "insert into subscriptions(id,tier,trial,valid_until,grace_until) values(?,'Plus',true,?,?)",
      UUID.randomUUID(),
      today.plusDays(13),
      today.plusDays(20)
    );
    access.log("Started subscription sandbox");
  }

  UUID invoice(Quote q) {
    long actor = write();
    active();
    if (
      exists(
        "select 1 from billing_invoices where id=? and author=? and tier=?",
        q.id,
        actor,
        q.tier.name()
      )
    ) return q.id;
    var u = limits.usage();
    fits(q.tier, u);
    require(
      !exists("select 1 from billing_invoices where state='Open'"),
      "Void or pay the open invoice first"
    );
    db.update(
      "insert into billing_invoices(id,author,tier,seats,unit_price,amount,currency,issued) values(?,?,?,?,?,?,'USD',?)",
      q.id,
      actor,
      q.tier.name(),
      u.employees(),
      q.tier.price,
      q.tier.price.multiply(BigDecimal.valueOf(u.employees())),
      limits.today()
    );
    access.log("Issued sandbox invoice " + q.id);
    return q.id;
  }

  void cancel(UUID id) {
    write();
    require(
      db.update(
        "update billing_invoices set state='Void',open_slot=null where id=? and state='Open'",
        id
      ) == 1,
      "Invoice unavailable"
    );
    access.log("Voided sandbox invoice " + id);
  }

  void pay(UUID id, Payment event) {
    long actor = write();
    var plan = active();
    if (
      exists(
        "select 1 from billing_events where id=? and invoice=? and amount=? and currency=? and actor=?",
        event.eventId,
        id,
        event.amount,
        event.currency,
        actor
      )
    ) return;
    require(
      !exists("select 1 from billing_events where id=?", event.eventId),
      "Event already used"
    );
    var rows = db.queryForList(
      "select tier,seats from billing_invoices where id=? and amount=? and currency=? and state='Open' for update",
      id,
      event.amount,
      event.currency
    );
    require(!rows.isEmpty(), "Check invoice state, amount and currency");
    var row = rows.getFirst();
    var tier = Tier.valueOf((String) row.get("tier"));
    var u = limits.usage();
    fits(tier, u);
    require(
      u.employees() == (int) row.get("seats"),
      "Seat count changed. Void the invoice and issue a new one."
    );
    var today = limits.today();
    var end = (
      plan.validUntil().isBefore(today) ? today.minusDays(1) : plan.validUntil()
    ).plusDays(30);
    db.update(
      "insert into billing_events(id,invoice,actor,amount,currency) values(?,?,?,?,?)",
      event.eventId,
      id,
      actor,
      event.amount,
      event.currency
    );
    db.update(
      "update billing_invoices set state='Paid',open_slot=null,starts=?,ends=? where id=?",
      end.minusDays(29),
      end,
      id
    );
    db.update(
      "update subscriptions set tier=?,trial=false,valid_until=?,grace_until=?,revision=revision+1",
      tier.name(),
      end,
      end.plusDays(7)
    );
    access.log("Applied sandbox event " + event.eventId);
  }

  void flag(Flag f) {
    write();
    require(
      db.update(
        "update subscriptions set daily_reports=?,revision=revision+1 where revision=?",
        f.enabled,
        f.revision
      ) == 1,
      "Refresh the subscription"
    );
    access.log("Changed daily report entitlement");
  }

  UUID grant(Ticket t) {
    long actor = write();
    allow(
      actor != t.recipient &&
        exists(
          "select 1 from employees where active and id=? and not exists(select 1 from departures x where x.employee=employees.id and x.cutoff<=current_timestamp)",
          t.recipient
        )
    );
    db.update(
      "insert into support_requests(id,author,recipient,subject,purpose,expires) values(?,?,?,?,?,?)",
      t.id,
      actor,
      t.recipient,
      t.subject.strip(),
      t.purpose.strip(),
      OffsetDateTime.now().plusMinutes(t.minutes)
    );
    notices.notifyUser(
      t.recipient,
      "support-grant:" + t.id,
      "A temporary usage support request is available in Subscription."
    );
    access.log("Granted usage support " + t.id);
    return t.id;
  }

  void revoke(UUID id) {
    long actor = write();
    require(
      db.update(
        "update support_requests set revoked=true where id=? and author=? and not revoked",
        id,
        actor
      ) == 1,
      "Grant unavailable"
    );
    access.log("Revoked usage support " + id);
  }

  private long recipient(UUID id) {
    long actor = access.id();
    org.lock();
    allow(
      exists(
        "select 1 from support_requests s join employees e on e.id=s.author where s.id=? and s.recipient=? and not s.revoked and s.expires>current_timestamp and e.active and e.access_role='ADMIN' and not exists(select 1 from departures x where x.employee=e.id and x.cutoff<=current_timestamp)",
        id,
        actor
      )
    );
    return actor;
  }

  Usage read(UUID id) {
    long actor = recipient(id);
    db.update(
      "insert into support_reads(id,request_id,actor) values(?,?,?)",
      UUID.randomUUID(),
      id,
      actor
    );
    access.log("Read support usage " + id);
    return limits.usage();
  }

  void resolve(UUID id, Resolution r) {
    recipient(id);
    require(
      db.update(
        "update support_requests set revoked=true,resolution=? where id=? and not revoked and expires>current_timestamp",
        r.note.strip(),
        id
      ) == 1,
      "Request expired"
    );
    access.log("Resolved usage support " + id);
  }
}
