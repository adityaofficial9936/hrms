package com.peoplecore.integration;

import com.peoplecore.identity.Access;
import com.peoplecore.identity.CompanyScope;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class ProbeWorker {

  private final Access access;
  private final JdbcTemplate db;
  private final CompanyScope scope;
  private final TransactionTemplate tx;
  private final Loopback receiver;

  ProbeWorker(
    Access access,
    JdbcTemplate db,
    CompanyScope scope,
    TransactionTemplate tx,
    Loopback receiver
  ) {
    this.access = access;
    this.db = db;
    this.scope = scope;
    this.tx = tx;
    this.receiver = receiver;
  }

  record Attempt(UUID id, int number) {}

  private Attempt claim(String company) {
    if (access.shared()) scope.publicCompany(company);
    db.update(
      "update integration_probes set state='Reconcile' where state in ('Sending','Awaiting') and next_at<=current_timestamp"
    );
    String permissions = access.shared()
      ? " and exists(select 1 from memberships m join accounts a on m.account_id=a.id where m.employee=e.id and m.tenant_id=e.tenant_id and m.active and a.email=e.email and a.verified) and exists(select 1 from role_permissions where role_name='ADMIN' and permission='integrations.manage')"
      : "";
    var rows = db.query(
      """
      select p.id,p.attempts from integration_probes p
      where p.state in ('Queued','Retry') and p.next_at<=current_timestamp
      and exists(select 1 from employees e where e.id=p.author and e.active and e.access_role='ADMIN'
      and not exists(select 1 from departures x where x.employee=e.id and x.cutoff<=current_timestamp)
      """ +
        permissions +
        ") order by p.created limit 1 for update",
      (rs, n) -> new Attempt(rs.getObject(1, UUID.class), rs.getInt(2) + 1)
    );
    if (rows.isEmpty()) return null;
    Attempt a = rows.getFirst();
    if (
      db.update(
        "update integration_probes set state='Sending',attempts=?,next_at=? where id=? and state in ('Queued','Retry')",
        a.number,
        OffsetDateTime.now().plusMinutes(2),
        a.id
      ) != 1
    ) return null;
    return a;
  }

  @Scheduled(
    initialDelayString = "${peoplecore.worker-delay:30000}",
    fixedDelay = 15000
  )
  public void tick() {
    if (!receiver.configured()) return;
    for (String company : access.shared()
      ? db.queryForList("select slug from companies where active", String.class)
      : List.of("local")) {
      try {
        var a = tx.execute(s -> claim(company));
        if (a == null) continue;
        var result = receiver.send(company, a.id);
        tx.executeWithoutResult(s -> {
          if (access.shared()) scope.publicCompany(company);
          String state =
            result == Loopback.Outcome.Retry && a.number >= 3
              ? "Failed"
              : result.name();
          int delay = result == Loopback.Outcome.Retry ? 30 * a.number : 300;
          db.update(
            "update integration_probes set state=?,next_at=? where id=? and state='Sending' and attempts=?",
            state,
            OffsetDateTime.now().plusSeconds(delay),
            a.id,
            a.number
          );
        });
      } catch (RuntimeException failure) {
        org.slf4j.LoggerFactory.getLogger(ProbeWorker.class).warn(
          "Connection check deferred ({})",
          failure.getClass().getSimpleName()
        );
      }
    }
  }
}
