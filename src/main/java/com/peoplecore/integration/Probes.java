package com.peoplecore.integration;

import static com.peoplecore.identity.Access.require;

import com.peoplecore.identity.Access;
import com.peoplecore.organization.Organization;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
class Probes {

  private final Access access;
  private final Organization org;
  private final JdbcTemplate db;
  private final Loopback receiver;

  Probes(Access access, Organization org, JdbcTemplate db, Loopback receiver) {
    this.access = access;
    this.org = org;
    this.db = db;
    this.receiver = receiver;
  }

  record Request(@NotNull UUID id) {}

  enum Outcome {
    Confirmed,
    NotReceived,
    Cancelled,
  }

  record Review(@NotNull Outcome outcome) {}

  private long admin() {
    long actor = access.id();
    if (
      (access.shared() &&
        !access.grant().permissions().contains("integrations.manage")) ||
      !Boolean.TRUE.equals(
        db.queryForObject(
          "select exists(select 1 from employees where active and id=? and access_role='ADMIN')",
          Boolean.class,
          actor
        )
      )
    ) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    return actor;
  }

  Map<String, Object> board() {
    admin();
    return Map.of(
      "keys",
      db.queryForList(
        "select id,label,created,expires,revoked from status_keys order by case when revoked is null and expires>current_timestamp then 0 else 1 end,created desc limit 100"
      ),
      "configured",
      receiver.configured(),
      "company",
      access.shared() ? access.grant().slug() : "local",
      "probes",
      db.queryForList(
        """
        select p.id,p.state,p.attempts,p.created,p.next_at,p.reviewed_at,r.received
        from integration_probes p left join integration_receipts r on r.probe_id=p.id
        order by p.created desc limit 100
        """
      )
    );
  }

  UUID enqueue(Request r) {
    long actor = admin();
    org.lock();
    require(receiver.configured(), "Local receiver is disabled");
    if (
      Boolean.TRUE.equals(
        db.queryForObject(
          "select exists(select 1 from integration_probes where id=? and author=?)",
          Boolean.class,
          r.id,
          actor
        )
      )
    ) return r.id;
    require(
      db.queryForObject(
        "select count(*) from integration_probes where state in ('Queued','Retry','Sending','Awaiting','Reconcile')",
        Integer.class
      ) < 10,
      "Resolve pending checks before queuing more"
    );
    db.update(
      "insert into integration_probes(id,author) values(?,?)",
      r.id,
      actor
    );
    access.log("Queued connection test " + r.id);
    return r.id;
  }

  void review(UUID id, Review r) {
    long actor = admin();
    String eligible =
      r.outcome == Outcome.Cancelled
        ? "state in ('Queued','Retry')"
        : "state='Reconcile'";
    require(
      db.update(
        "update integration_probes set state=?,reviewed_by=?,reviewed_at=current_timestamp where id=? and " +
          eligible,
        r.outcome.name(),
        actor,
        id
      ) == 1,
      "Refresh the connection check"
    );
    access.log("Reviewed connection test " + id + " " + r.outcome.name());
  }

  void receipt(String company, String time, String signature, String event) {
    if (
      event.length() != 36 ||
      !receiver.valid(company, time, event, signature) ||
      (!access.shared() && !company.equals("local"))
    ) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    access.publicCompany(company);
    UUID id;
    try {
      id = UUID.fromString(event);
    } catch (IllegalArgumentException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }
    var states = db.queryForList(
      "select state from integration_probes where id=? for update",
      String.class,
      id
    );
    require(!states.isEmpty(), "Unknown connection check");
    String state = states.getFirst();
    if (state.equals("Delivered")) return;
    require(
      Set.of("Sending", "Awaiting", "Reconcile").contains(state),
      "Check is not awaiting a receipt"
    );
    db.update(
      "insert into integration_receipts(id,probe_id) values(?,?)",
      UUID.randomUUID(),
      id
    );
    db.update("update integration_probes set state='Delivered' where id=?", id);
  }

  record KeyInput(
    @NotBlank @Size(max = 80) String label,
    @Min(1) @Max(90) int days
  ) {}

  record Issued(UUID id, String secret) {
    @Override
    public String toString() {
      return "Issued[redacted]";
    }
  }

  private final SecureRandom random = new SecureRandom();

  private static String digest(String secret) {
    try {
      return HexFormat.of().formatHex(
        MessageDigest.getInstance("SHA-256").digest(
          secret.getBytes(StandardCharsets.US_ASCII)
        )
      );
    } catch (NoSuchAlgorithmException ex) {
      throw new IllegalStateException("Digest unavailable");
    }
  }

  Issued issue(KeyInput input) {
    long actor = admin();
    org.lock();
    require(
      db.queryForObject(
        "select count(*) from status_keys where revoked is null and expires>current_timestamp",
        Integer.class
      ) < 20,
      "Revoke an active key before issuing another"
    );
    byte[] bytes = new byte[32];
    random.nextBytes(bytes);
    String secret =
      "pc_status_" +
      Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    var id = UUID.randomUUID();
    db.update(
      "insert into status_keys(id,author,label,digest,expires) values(?,?,?,?,?)",
      id,
      actor,
      input.label.strip(),
      digest(secret),
      OffsetDateTime.now(ZoneOffset.UTC).plusDays(input.days)
    );
    access.log("Issued status key " + id);
    return new Issued(id, secret);
  }

  void revoke(UUID id) {
    long actor = admin();
    require(
      db.update(
        "update status_keys set revoked=current_timestamp,revoked_by=? where id=? and revoked is null",
        actor,
        id
      ) == 1,
      "Key unavailable"
    );
    access.log("Revoked status key " + id);
  }

  Map<String, Object> status(String company, String key) {
    if (
      !company.matches("[a-z0-9-]{1,64}") ||
      (!access.shared() && !company.equals("local")) ||
      !key.matches("pc_status_[a-zA-Z0-9_-]{43}")
    ) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    access.publicCompany(company);
    String membership = access.shared()
      ? " and exists(select 1 from memberships m join accounts a on a.id=m.account_id where m.tenant_id=e.tenant_id and m.employee=e.id and m.active and a.verified and a.email=e.email) and exists(select 1 from role_permissions where role_name='ADMIN' and permission='integrations.manage')"
      : "";
    if (
      !Boolean.TRUE.equals(
        db.queryForObject(
          """
          select exists(select 1 from status_keys k join employees e on e.id=k.author
          where k.digest=? and k.revoked is null and k.expires>current_timestamp and e.active and e.access_role='ADMIN'
          and not exists(select 1 from departures x where x.employee=e.id and x.cutoff<=current_timestamp)
          """ +
            membership +
            ")",
          Boolean.class,
          digest(key)
        )
      )
    ) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    var states = db.queryForList(
      "select state from integration_probes order by created desc limit 1",
      String.class
    );
    return Map.of(
      "configured",
      receiver.configured(),
      "lastCheck",
      states.isEmpty() ? "None" : states.getFirst()
    );
  }
}
