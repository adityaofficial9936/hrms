package com.peoplecore.operations;

import static com.peoplecore.identity.Access.require;

import com.peoplecore.payroll.PayOffice;
import jakarta.validation.constraints.*;
import java.math.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class Expenses {

  private final Operations o;
  private final JdbcTemplate db;

  private final PayOffice payroll;

  Expenses(Operations o, PayOffice payroll) {
    this.payroll = payroll;
    this.o = o;
    db = o.db;
  }

  record Category(
    @NotBlank @Size(max = 80) String name,
    @NotNull
    @Positive
    @Digits(integer = 12, fraction = 2)
    BigDecimal limitAmount,
    @Positive @Digits(integer = 8, fraction = 2) BigDecimal perKm
  ) {}

  record Claim(
    @NotNull UUID id,
    @NotNull UUID category,
    @NotNull LocalDate incurred,
    @NotBlank @Size(max = 180) String purpose,
    @NotBlank @Size(max = 60) String center,
    UUID project,
    UUID receipt,
    @Positive @Digits(integer = 12, fraction = 2) BigDecimal amount,
    @Positive @Digits(integer = 8, fraction = 2) BigDecimal distance
  ) {}

  enum Stage {
    Submitted,
    Reviewed,
  }

  record Decision(
    @NotNull Stage stage,
    @NotNull
    @PositiveOrZero
    @Digits(integer = 12, fraction = 2)
    BigDecimal amount
  ) {}

  record Payment(
    @NotNull UUID id,
    @NotBlank @Size(max = 80) String reference,
    YearMonth previewMonth,
    @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal amount
  ) {}

  Map<String, Object> board() {
    long actor = o.access.id();
    boolean staff = o.staff(actor),
      finance = o.finance(actor);
    var rows = db.queryForList(
      """
      select c.id,c.employee,e.name,c.incurred,c.purpose,c.center,p.name as project_name,c.distance,t.name as category,t.currency,
      c.amount,c.reviewed,c.approved,c.paid,c.state,case when ? or c.employee=? then c.receipt end as receipt,c.reviewer
      from claims c join employees e on e.id=c.employee join expense_types t on t.id=c.category left join projects p on p.id=c.project
      where ? or c.employee=? or (? and
      """ +
        Operations.REVIEW +
        ") order by c.incurred desc,c.purpose",
      staff,
      actor,
      staff,
      actor,
      o.permission("operations.review"),
      actor,
      actor
    );
    for (var row : rows) {
      long owner = (long) row.get("employee");
      row.put(
        "canReview",
        row.get("state").equals("Submitted")
          ? o.reviews(actor, owner)
          : row.get("state").equals("Reviewed") &&
              finance &&
              owner != actor &&
              !Objects.equals(row.get("reviewer"), actor)
      );
      row.remove("reviewer");
    }
    return Map.of(
      "staff",
      staff,
      "finance",
      finance,
      "currency",
      o.org.settings().currency(),
      "today",
      o.today(),
      "claims",
      rows,
      "categories",
      db.queryForList(
        "select id,name,ceiling_amount,per_km,currency from expense_types order by name"
      ),
      "receipts",
      db.queryForList(
        "select id,title as name,revision from private_documents where employee=? and category='Personal' and state='Approved' and (expires is null or expires>=?) order by created desc",
        actor,
        o.today()
      ),
      "projects",
      db.queryForList(
        "select p.id,p.name from projects p join project_members m on p.id=m.project where m.employee=?",
        actor
      ),
      "payments",
      db.queryForList(
        "select r.claim_id,r.amount,r.reference_code,r.recorded,p.period_start from reimbursements r left join pay_changes p on p.id=r.preview_change join claims c on c.id=r.claim_id where ? or c.employee=? order by r.recorded desc",
        finance,
        actor
      )
    );
  }

  UUID category(Category c) {
    o.write("people.write");
    UUID id = UUID.randomUUID();
    db.update(
      "insert into expense_types(id,name,ceiling_amount,per_km,currency) values(?,?,?,?,?)",
      id,
      c.name.strip(),
      c.limitAmount,
      c.perKm,
      o.org.settings().currency()
    );
    o.access.log("Created expense category " + id);
    return id;
  }

  UUID claim(Claim c) {
    long actor = o.write(null);
    var types = db.queryForList(
      "select per_km,ceiling_amount from expense_types where id=?",
      c.category
    );
    require(!types.isEmpty(), "Unknown expense category");
    var t = types.getFirst();
    BigDecimal rate = (BigDecimal) t.get("per_km");
    require(
      rate == null
        ? c.amount != null && c.distance == null
        : c.distance != null && c.amount == null,
      "Enter amount or mileage as configured"
    );
    BigDecimal total =
      rate == null
        ? c.amount
        : rate.multiply(c.distance).setScale(2, RoundingMode.HALF_UP);
    require(
      total.signum() > 0 &&
        total.compareTo((BigDecimal) t.get("ceiling_amount")) <= 0,
      "Outside category limit"
    );
    if (
      o.exists(
        "select 1 from claims where id=? and employee=? and category=? and incurred=? and purpose=? and center=? and amount=? and distance is not distinct from ? and project is not distinct from ? and receipt is not distinct from ?",
        c.id,
        actor,
        c.category,
        c.incurred,
        c.purpose.strip(),
        c.center.strip(),
        total,
        c.distance,
        c.project,
        c.receipt
      )
    ) return c.id;
    require(!c.incurred.isAfter(o.today()), "Choose today or earlier");
    if (c.project != null) o.allow(
      o.exists(
        "select 1 from project_members where project=? and employee=?",
        c.project,
        actor
      )
    );
    if (c.receipt != null) {
      o.allow(
        o.exists(
          "select 1 from private_documents where id=? and employee=? and category='Personal' and state='Approved' and (expires is null or expires>=?)",
          c.receipt,
          actor,
          o.today()
        )
      );
      require(
        !o.exists("select 1 from claims where receipt=?", c.receipt),
        "Receipt already claimed"
      );
    }
    db.update(
      "insert into claims(id,employee,category,incurred,purpose,center,project,receipt,amount,distance) values(?,?,?,?,?,?,?,?,?,?)",
      c.id,
      actor,
      c.category,
      c.incurred,
      c.purpose.strip(),
      c.center.strip(),
      c.project,
      c.receipt,
      total,
      c.distance
    );
    o.access.log("Submitted claim " + c.id);
    return c.id;
  }

  private Map<String, Object> locked(UUID id) {
    var rows = db.queryForList(
      "select employee,state,reviewer,amount,reviewed,approved,paid from claims where id=? for update",
      id
    );
    require(!rows.isEmpty(), "Unknown claim");
    return rows.getFirst();
  }

  void decide(UUID id, Decision d) {
    long actor = o.write(null);
    var row = locked(id);
    long owner = (long) row.get("employee");
    boolean first = d.stage == Stage.Submitted;
    o.allow(
      first
        ? o.reviews(actor, owner)
        : o.finance(actor) &&
            actor != owner &&
            !Objects.equals(row.get("reviewer"), actor)
    );
    require(
      row.get("state").equals(d.stage.name()),
      "Claim already reviewed or wrong stage"
    );
    require(
      d.amount.compareTo((BigDecimal) row.get(first ? "amount" : "reviewed")) <=
        0,
      "Cannot increase the requested or reviewed amount"
    );
    String next =
      d.amount.signum() == 0 ? "Rejected" : first ? "Reviewed" : "Approved";
    db.update(
      first
        ? "update claims set state=?,reviewer=?,reviewed=? where id=?"
        : "update claims set state=?,finance=?,approved=? where id=?",
      next,
      actor,
      d.amount,
      id
    );
    o.changed(
      owner,
      "Claim " + d.stage + " " + id,
      "Your expense review has been updated."
    );
  }

  void pay(UUID id, Payment p) {
    long actor = o.write(null);
    o.allow(o.finance(actor));
    var row = locked(id);
    long owner = (long) row.get("employee");
    o.allow(actor != owner);
    String reference = p.reference.strip();
    if (
      o.exists(
        "select 1 from reimbursements r left join pay_changes p on p.id=r.preview_change where r.id=? and r.actor=? and r.claim_id=? and r.amount=? and r.reference_code=? and p.period_start is not distinct from ?",
        p.id,
        actor,
        id,
        p.amount,
        reference,
        p.previewMonth == null ? null : p.previewMonth.atDay(1)
      )
    ) return;
    require(
      Set.of("Approved", "Partial").contains(row.get("state")),
      "Claim is not payable"
    );
    BigDecimal paid = ((BigDecimal) row.get("paid")).add(p.amount);
    int cmp = paid.compareTo((BigDecimal) row.get("approved"));
    require(cmp <= 0, "Exceeds remaining balance");
    UUID preview = null;
    if (p.previewMonth != null) {
      var unit = db.queryForObject(
        "select t.currency from claims c join expense_types t on t.id=c.category where c.id=?",
        String.class,
        id
      );
      preview = payroll.previewReimbursement(
        owner,
        p.previewMonth,
        p.amount,
        unit
      );
    }
    db.update(
      "insert into reimbursements(id,claim_id,actor,amount,reference_code,preview_change) values(?,?,?,?,?,?)",
      p.id,
      id,
      actor,
      p.amount,
      reference,
      preview
    );
    db.update(
      "update claims set state=?,paid=? where id=?",
      cmp == 0 ? "Paid" : "Partial",
      paid,
      id
    );
    o.changed(
      owner,
      "Reimbursement " + p.id,
      "A reimbursement has been recorded."
    );
  }
}
