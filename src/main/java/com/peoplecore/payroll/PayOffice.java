package com.peoplecore.payroll;

import static com.peoplecore.identity.Access.require;
import static com.peoplecore.payroll.PayrollMath.*;
import static org.springframework.http.HttpStatus.FORBIDDEN;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.peoplecore.identity.Access;
import com.peoplecore.organization.Organization;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class PayOffice {

  private final Access access;
  private final JdbcTemplate db;
  private final Organization org;
  private final ObjectMapper mapper;

  PayOffice(
    Access access,
    JdbcTemplate db,
    Organization org,
    ObjectMapper mapper
  ) {
    this.access = access;
    this.db = db;
    this.org = org;
    this.mapper = mapper;
  }

  record Assignment(
    @Positive long employee,
    @NotNull YearMonth effective,
    @NotNull @Valid Terms components
  ) {}

  record Change(
    @NotNull UUID id,
    @Positive long employee,
    @NotNull YearMonth period,
    @NotNull Category category,
    @NotNull @Positive @Digits(integer = 11, fraction = 2) BigDecimal amount
  ) {}

  record Review(@NotNull UUID id, boolean rule, @NotNull Boolean accepted) {}

  record Month(@NotNull YearMonth period) {}

  record Save(
    @NotNull YearMonth period,
    @NotNull UUID id,
    @NotBlank @Size(max = 64) String token
  ) {}

  record Line(
    long employee,
    String name,
    UUID termsId,
    int revision,
    Terms terms,
    LocalDate joined,
    int eligible,
    int overtimeMinutes,
    List<Item> changes,
    Totals totals
  ) {}

  record Preview(
    YearMonth period,
    String currency,
    List<Line> lines,
    BigDecimal gross,
    BigDecimal deductions,
    BigDecimal reimbursements,
    BigDecimal net,
    BigDecimal cost
  ) {}

  record Quote(Preview preview, String token) {}

  private String encode(Object value) {
    try {
      return mapper.writeValueAsString(value);
    } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
      throw new IllegalStateException("Payroll serialization failed");
    }
  }

  private <T> T decode(String json, Class<T> type) {
    try {
      return mapper.readValue(json, type);
    } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
      throw new IllegalStateException("Invalid payroll snapshot");
    }
  }

  private boolean any(String query, Object... args) {
    return db.queryForObject(
      "select exists(" + query + ")",
      Boolean.class,
      args
    );
  }

  private long staff(boolean lock) {
    long actor = access.id();
    if (
      !any(
        "select 1 from employees where id=? and active and access_role in ('ADMIN','HR')",
        actor
      ) ||
      (access.shared() &&
        !access.grant().permissions().contains("payroll.generate"))
    ) throw new ResponseStatusException(FORBIDDEN);
    if (lock) org.lock();
    return actor;
  }

  private void employee(long id) {
    require(
      any("select 1 from employees where id=? and active", id),
      "Employee unavailable"
    );
  }

  private void unlocked(LocalDate day) {
    require(
      !any("select 1 from pay_previews where period_start=?", day),
      "Preview already locked. Choose another month."
    );
  }

  private String currency() {
    String code = org.settings().currency();
    require(
      Currency.getInstance(code).getDefaultFractionDigits() == 2,
      "Preview supports two-decimal currencies only"
    );
    return code;
  }

  Map<String, Object> board() {
    staff(false);
    access.log("Viewed payroll input register");
    return Map.of(
      "currency",
      org.settings().currency(),
      "terms",
      db.queryForList(
        "select p.id,p.author,p.employee,e.name,p.effective,p.revision,p.currency,p.components from pay_terms p join employees e on p.employee=e.id order by p.effective desc,p.revision desc,e.name"
      ),
      "changes",
      db.queryForList(
        "select c.id,e.name,c.employee,c.period_start,c.currency,c.category,c.amount,c.reverses from pay_changes c join employees e on e.id=c.employee order by c.created desc"
      ),
      "rules",
      db.queryForList(
        "select id,author,evidence from pay_rules order by created desc"
      ),
      "checks",
      db.queryForList(
        "select reviewer,rule_id,terms_id,stage,accepted,created from pay_checks order by created"
      ),
      "history",
      db.queryForList(
        "select id,period_start,author,currency,created from pay_previews order by period_start desc"
      ),
      "liveEnabled",
      false
    );
  }

  void propose(RuleEvidence rule) {
    long actor = staff(true);
    rule.replay();
    String region = rule.jurisdiction().strip().toUpperCase(Locale.ROOT),
      scope = rule.applicability().strip().toUpperCase(Locale.ROOT);
    require(
      !any(
        """
        select 1 from pay_rules r where jurisdiction=? and applicability=? and code=? and starts<=? and ends>=?
        and not exists(select 1 from pay_checks c where c.rule_id=r.id and not c.accepted)
        """,
        region,
        scope,
        rule.code(),
        rule.ends(),
        rule.starts()
      ),
      "Rule overlaps an existing version"
    );
    var id = UUID.randomUUID();
    db.update(
      "insert into pay_rules(id,author,jurisdiction,applicability,code,version_label,starts,ends,evidence) values(?,?,?,?,?,?,?,?,?)",
      id,
      actor,
      region,
      scope,
      rule.code(),
      rule.version().strip(),
      rule.starts(),
      rule.ends(),
      encode(rule)
    );
    access.log("Proposed unverified payroll rule " + id);
  }

  List<UUID> coverage(UUID id, Month month) {
    staff(true);
    var from = month.period.atDay(1);
    var through = month.period.atEndOfMonth();
    var versions = db.queryForList(
      """
      select r.id,r.evidence from pay_rules anchor join pay_rules r
      on r.jurisdiction=anchor.jurisdiction and r.applicability=anchor.applicability and r.code=anchor.code
      where anchor.id=? and r.starts<=? and r.ends>=?
      and (select count(*) from pay_checks c where c.rule_id=r.id and c.accepted)=2 order by r.starts
      """,
      id,
      through,
      from
    );
    List<UUID> matched = new ArrayList<>();
    LocalDate cursor = from;
    for (var version : versions) {
      var evidence = decode(
        (String) version.get("evidence"),
        RuleEvidence.class
      );
      require(
        !evidence.starts().isAfter(cursor) &&
          (matched.isEmpty() || cursor.equals(evidence.starts())),
        "Missing or overlapping reviewed versions"
      );
      evidence.replay();
      matched.add((UUID) version.get("id"));
      cursor = evidence.ends().isAfter(through)
        ? through.plusDays(1)
        : evidence.ends().plusDays(1);
    }
    require(
      cursor.isAfter(through),
      "No complete reviewed coverage for this month"
    );
    access.log("Checked rule evidence coverage " + month.period);
    return matched;
  }

  void assign(Assignment input) {
    long actor = staff(true);
    employee(input.employee);
    var day = input.effective.atDay(1);
    require(
      !any("select 1 from pay_previews where period_start>=?", day),
      "A later preview is locked. Use a forward revision or adjustment."
    );
    var json = encode(input.components);
    var currency = currency();
    var existing = db.queryForList(
      "select components,currency,revision from pay_terms where employee=? and effective=? order by revision desc limit 1",
      input.employee,
      day
    );
    int revision = 1;
    if (!existing.isEmpty()) {
      var latest = existing.getFirst();
      if (
        currency.equals(latest.get("currency")) &&
        decode((String) latest.get("components"), Terms.class).equals(
          input.components
        )
      ) return;
      revision = ((Number) latest.get("revision")).intValue() + 1;
    }
    var id = UUID.randomUUID();
    db.update(
      "insert into pay_terms(id,employee,author,effective,revision,currency,components) values(?,?,?,?,?,?,?)",
      id,
      input.employee,
      actor,
      day,
      revision,
      currency,
      json
    );
    access.log("Created salary input revision " + id);
  }

  void check(Review r) {
    long actor = staff(true);
    String key = r.rule ? "rule_id" : "terms_id";
    var rows = db.queryForList(
      r.rule
        ? "select author,evidence from pay_rules where id=?"
        : "select author,employee from pay_terms where id=?",
      r.id
    );
    require(!rows.isEmpty(), "Input unavailable");
    var row = rows.getFirst();
    require(
      !Objects.equals(row.get("author"), actor) &&
        !Objects.equals(row.get("employee"), actor),
      "Independent reviewer required"
    );
    var prior = db.queryForList(
      "select reviewer,accepted from pay_checks where " + key + "=?",
      r.id
    );
    require(
      prior.isEmpty() ||
        (prior.size() == 1 &&
          Boolean.TRUE.equals(prior.getFirst().get("accepted")) &&
          !Objects.equals(prior.getFirst().get("reviewer"), actor)),
      "Already reviewed or closed"
    );
    if (!prior.isEmpty()) require(
      any("select 1 from employees where id=? and access_role='ADMIN'", actor),
      "Second review requires an administrator"
    );
    if (r.rule && r.accepted) decode(
      (String) row.get("evidence"),
      RuleEvidence.class
    ).replay();
    String stage = prior.isEmpty() ? "Review" : "Admin";
    db.update(
      "insert into pay_checks(id,reviewer," +
        key +
        ",stage,accepted) values(?,?,?,?,?)",
      UUID.randomUUID(),
      actor,
      r.id,
      stage,
      r.accepted
    );
    access.log(
      "Payroll input " +
        r.id +
        " " +
        stage +
        (r.accepted ? " checked" : " rejected")
    );
  }

  public UUID previewReimbursement(
    long employee,
    YearMonth period,
    BigDecimal amount,
    String unit
  ) {
    staff(true);
    require(currency().equals(unit), "Claim and payroll currencies differ");
    require(
      amount.signum() > 0 && amount.precision() - amount.scale() <= 11,
      "Outside payroll amount range"
    );
    UUID id = UUID.randomUUID();
    change(new Change(id, employee, period, Category.Reimbursement, amount));
    return id;
  }

  void change(Change c) {
    long actor = staff(true);
    var day = c.period.atDay(1);
    if (any("select 1 from pay_changes where id=?", c.id)) {
      require(
        any(
          "select 1 from pay_changes where id=? and author=? and employee=? and period_start=? and category=? and amount=? and reverses is null",
          c.id,
          actor,
          c.employee,
          day,
          c.category.name(),
          c.amount
        ),
        "Adjustment reference reused"
      );
      return;
    }
    employee(c.employee);
    unlocked(day);
    db.update(
      "insert into pay_changes(id,employee,author,period_start,currency,category,amount) values(?,?,?,?,?,?,?)",
      c.id,
      c.employee,
      actor,
      day,
      currency(),
      c.category.name(),
      c.amount
    );
    access.log("Payroll adjustment " + c.id);
  }

  void reverse(UUID id, Month m) {
    long actor = staff(true);
    var day = m.period.atDay(1);
    unlocked(day);
    require(
      db.update(
        """
        insert into pay_changes(id,employee,author,period_start,currency,category,amount,reverses)
        select ?,employee,?,?,currency,category,amount,id from pay_changes c where id=? and currency=? and reverses is null
        and period_start<=? and (category<>'UnpaidHours' or period_start=?)
        and not exists(select 1 from pay_changes r where r.reverses=c.id)
        """,
        UUID.randomUUID(),
        actor,
        day,
        id,
        currency(),
        day,
        day
      ) == 1,
      "Unavailable reversal. Correct locked unpaid hours with arrears."
    );
    access.log("Reversed payroll adjustment " + id);
  }

  private Preview calculate(YearMonth period) {
    var day = period.atDay(1);
    unlocked(day);
    String currency = currency();
    List<Line> lines = new ArrayList<>();
    var rows = db.queryForList(
      """
      select e.name,e.joined,p.* from pay_terms p join employees e on e.id=p.employee
      where e.active and e.joined<=? and p.effective<=?
      and not exists(select 1 from pay_terms t where t.employee=p.employee and t.effective<=? and
      (t.effective>p.effective or (t.effective=p.effective and t.revision>p.revision))) order by p.employee
      """,
      period.atEndOfMonth(),
      day,
      day
    );
    var adjustments = db.queryForList(
      "select * from pay_changes where period_start=? order by id",
      day
    );
    var changes = new HashMap<Long, List<Item>>();
    for (var row : adjustments) {
      require(
        currency.equals(row.get("currency")),
        "Adjustment currency mismatch"
      );
      changes
        .computeIfAbsent((Long) row.get("employee"), k -> new ArrayList<>())
        .add(
          new Item(
            (UUID) row.get("id"),
            Category.valueOf((String) row.get("category")),
            (BigDecimal) row.get("amount"),
            (UUID) row.get("reverses")
          )
        );
    }
    for (var row : rows) {
      long employee = (Long) row.get("employee");
      var id = (UUID) row.get("id");
      require(
        currency.equals(row.get("currency")),
        "Revise salary inputs in the current currency"
      );
      require(
        !any("select 1 from pay_checks where terms_id=? and not accepted", id),
        "Replace rejected salary inputs"
      );
      var joined = LocalDate.parse(row.get("joined").toString());
      var first = joined.isAfter(day) ? joined : day;
      int eligible = period.lengthOfMonth() - first.getDayOfMonth() + 1;
      var terms = decode((String) row.get("components"), Terms.class);
      int minutes = db.queryForObject(
        "select coalesce(sum(extra_min),0) from attendance where employee=? and work_day between ? and ? and departure is not null",
        Integer.class,
        employee,
        first,
        period.atEndOfMonth()
      );
      var items = changes.getOrDefault(employee, List.of());
      changes.remove(employee);
      lines.add(
        new Line(
          employee,
          (String) row.get("name"),
          id,
          (Integer) row.get("revision"),
          terms,
          joined,
          eligible,
          minutes,
          items,
          compute(terms, period.lengthOfMonth(), eligible, minutes, items)
        )
      );
    }
    require(
      changes.isEmpty(),
      "A monthly adjustment has no eligible salary assignment"
    );
    require(!lines.isEmpty(), "Add an eligible salary structure first");
    BigDecimal gross = BigDecimal.ZERO,
      deductions = BigDecimal.ZERO,
      net = BigDecimal.ZERO,
      cost = BigDecimal.ZERO,
      reimbursements = BigDecimal.ZERO;
    for (var line : lines) {
      gross = gross.add(line.totals.gross());
      deductions = deductions.add(line.totals.deductions());
      net = net.add(line.totals.net());
      cost = cost.add(line.totals.cost());
      reimbursements = reimbursements.add(line.totals.reimbursement());
    }
    require(
      gross.add(reimbursements).subtract(deductions).compareTo(net) == 0,
      "Totals do not reconcile"
    );
    return new Preview(
      period,
      currency,
      lines,
      gross,
      deductions,
      reimbursements,
      net,
      cost
    );
  }

  private String token(Preview preview) {
    try {
      return HexFormat.of().formatHex(
        java.security.MessageDigest.getInstance("SHA-256").digest(
          encode(preview).getBytes(java.nio.charset.StandardCharsets.UTF_8)
        )
      );
    } catch (java.security.NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  Quote preview(Month m) {
    staff(true);
    var result = calculate(m.period);
    access.log("Previewed simulated payroll " + m.period);
    return new Quote(result, token(result));
  }

  Preview save(Save input) {
    long actor = staff(true);
    var day = input.period.atDay(1);
    if (any("select 1 from pay_previews where id=?", input.id)) {
      var stored = read(input.id);
      require(
        stored.period.equals(input.period) &&
          token(stored).equals(input.token) &&
          any(
            "select 1 from pay_previews where id=? and author=?",
            input.id,
            actor
          ),
        "Snapshot reference reused"
      );
      return stored;
    }
    var result = calculate(input.period);
    require(
      token(result).equals(input.token),
      "Inputs changed. Refresh the preview."
    );
    db.update(
      "insert into pay_previews(id,author,period_start,currency,snapshot) values(?,?,?,?,?)",
      input.id,
      actor,
      day,
      result.currency,
      encode(result)
    );
    access.log("Locked simulated payroll " + input.id);
    return result;
  }

  Preview read(UUID id) {
    staff(false);
    var rows = db.queryForList(
      "select snapshot from pay_previews where id=?",
      String.class,
      id
    );
    require(!rows.isEmpty(), "Preview unavailable");
    access.log("Viewed payroll preview " + id);
    return decode(rows.getFirst(), Preview.class);
  }
}
