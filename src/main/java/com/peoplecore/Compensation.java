package com.peoplecore;

import static com.peoplecore.Access.require;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@Transactional
class Compensation {

  final Access a;
  final JdbcTemplate db;

  Compensation(Access a) {
    this.a = a;
    db = a.db;
  }

  record Pay(
    @Positive long employee,
    @NotNull @Pattern(regexp = "[0-9]{4}-(0[1-9]|1[0-2])") String period,
    @NotNull @Positive @Digits(integer = 11, fraction = 2) BigDecimal basic,
    @NotNull
    @PositiveOrZero
    @Digits(integer = 11, fraction = 2)
    BigDecimal allowances,
    @NotNull
    @PositiveOrZero
    @Digits(integer = 11, fraction = 2)
    BigDecimal deductions
  ) {
    BigDecimal net() {
      return basic.add(allowances).subtract(deductions);
    }
  }

  @PostMapping("/payroll/generate")
  @PreAuthorize("hasAnyRole('ADMIN','HR')")
  void pay(@Valid @RequestBody Pay p) {
    require(p.net().signum() >= 0, "Deductions exceed earnings");
    a.log("Generated simulated payslip " + p.period + " for #" + p.employee);
    require(
      db.update(
        "insert into payroll(employee,period,basic,allowances,deductions,net) select id,?,?,?,?,? from employees where id=? and active=true",
        p.period,
        p.basic,
        p.allowances,
        p.deductions,
        p.net(),
        p.employee
      ) == 1,
      "Employee unavailable"
    );
  }

  record Goal(
    @Positive long employee,
    @NotBlank @Size(max = 400) String goal,
    @NotNull LocalDate due
  ) {}

  void check(long employee) {
    require(
      db.queryForObject(
        "select count(*) from employees m join employees e on e.id=? where m.id=? and m.id<>e.id and (m.access_role in ('ADMIN','HR') or (m.access_role='MANAGER' and m.department=e.department))",
        Integer.class,
        employee,
        a.id()
      ) == 1,
      "Choose another employee in your team"
    );
  }

  @PostMapping("/reviews")
  void goal(@Valid @RequestBody Goal g) {
    check(g.employee);
    a.log("Assigned goal to #" + g.employee);
    db.update(
      "insert into reviews(employee,goal,due) values(?,?,?)",
      g.employee,
      g.goal,
      g.due
    );
  }

  record Review(
    @NotBlank @Size(max = 400) String feedback,
    @Min(1) @Max(5) int rating
  ) {}

  @PatchMapping("/reviews/{id}")
  void review(@PathVariable long id, @Valid @RequestBody Review r) {
    var owner = db.queryForList(
      "select employee from reviews where id=?",
      Long.class,
      id
    );
    require(!owner.isEmpty(), "Unknown goal");
    check(owner.getFirst());
    a.log("Reviewed goal #" + id);
    require(
      db.update(
        "update reviews set feedback=?,rating=? where id=? and rating is null",
        r.feedback,
        r.rating,
        id
      ) == 1,
      "Already reviewed"
    );
  }
}
