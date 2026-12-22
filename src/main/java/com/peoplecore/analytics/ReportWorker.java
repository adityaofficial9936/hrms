package com.peoplecore.analytics;

import com.peoplecore.identity.*;
import com.peoplecore.organization.Organization;
import java.time.*;
import java.util.*;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class ReportWorker {

  private final JdbcTemplate db;
  private final CompanyScope scope;
  private final TransactionTemplate tx;
  private final Analytics analytics;
  private final Organization org;
  private final boolean shared;

  private final com.peoplecore.platform.Entitlements limits;

  ReportWorker(
    com.peoplecore.platform.Entitlements limits,
    JdbcTemplate db,
    CompanyScope scope,
    org.springframework.transaction.PlatformTransactionManager manager,
    Analytics analytics,
    Organization org,
    Access access
  ) {
    this.limits = limits;
    this.db = db;
    this.scope = scope;
    this.analytics = analytics;
    this.org = org;
    shared = access.shared();
    tx = new TransactionTemplate(manager);
    tx.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
  }

  @Scheduled(
    initialDelayString = "${peoplecore.worker-delay:30000}",
    fixedDelay = 300000
  )
  public void tick() {
    for (String slug : shared
      ? db.queryForList("select slug from companies where active", String.class)
      : List.of("")) {
      try {
        tx.executeWithoutResult(status -> {
          if (shared) scope.publicCompany(slug);
          db.update(
            "delete from report_snapshots where expires<=current_timestamp"
          );
          LocalDate today = LocalDate.now(ZoneId.of(org.settings().zone()));
          String grant = shared
            ? " and exists(select 1 from memberships m join accounts a on a.id=m.account_id where m.tenant_id=e.tenant_id and m.employee=e.id and m.active and a.verified and a.email=e.email) and (select count(*) from role_permissions where role_name='ADMIN' and permission in ('analytics.view','analytics.export','payroll.generate'))=3"
            : "";
          var owners = db.queryForList(
            """
            select s.owner_id from report_subscriptions s join employees e on e.id=s.owner_id
            where s.enabled and s.due<=? and e.active and e.access_role='ADMIN'
            and not exists(select 1 from departures x where x.employee=e.id and x.cutoff<=current_timestamp)
            """ +
              grant +
              " for update",
            Long.class,
            today
          );
          if (owners.isEmpty() || !limits.daily()) return;
          for (long owner : owners) {
            LocalDate day = today.minusDays(1);
            analytics.capture(
              owner,
              true,
              new Analytics.Filter(day, day, null, null),
              today
            );
            db.update(
              "update report_subscriptions set due=? where owner_id=?",
              today.plusDays(1),
              owner
            );
          }
        });
      } catch (RuntimeException failure) {
        LoggerFactory.getLogger(ReportWorker.class).warn(
          "Report refresh deferred ({})",
          failure.getClass().getSimpleName()
        );
      }
    }
  }
}
