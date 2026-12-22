package com.peoplecore.payroll;

import static com.peoplecore.identity.Access.require;

import jakarta.validation.constraints.*;
import java.math.*;
import java.util.*;

final class PayrollMath {

  private PayrollMath() {}

  record Terms(
    @NotNull @Positive @Digits(integer = 11, fraction = 2) BigDecimal basic,
    @NotNull
    @PositiveOrZero
    @Digits(integer = 11, fraction = 2)
    BigDecimal housing,
    @NotNull
    @PositiveOrZero
    @Digits(integer = 11, fraction = 2)
    BigDecimal allowances,
    @NotNull
    @PositiveOrZero
    @Digits(integer = 11, fraction = 2)
    BigDecimal employeeContribution,
    @NotNull
    @PositiveOrZero
    @Digits(integer = 11, fraction = 2)
    BigDecimal employerContribution,
    @NotNull
    @PositiveOrZero
    @Digits(integer = 11, fraction = 2)
    BigDecimal overtimeRate
  ) {}

  enum Category {
    Bonus,
    Incentive,
    Arrears,
    Reimbursement,
    Loan,
    Advance,
    Deduction,
    UnpaidHours,
  }

  record Item(UUID id, Category category, BigDecimal amount, UUID reverses) {}

  record Totals(
    BigDecimal fixed,
    BigDecimal loss,
    BigDecimal overtime,
    BigDecimal variable,
    BigDecimal reimbursement,
    BigDecimal gross,
    BigDecimal deductions,
    BigDecimal employer,
    BigDecimal cost,
    BigDecimal net
  ) {}

  static BigDecimal ratio(BigDecimal amount, int n, int d) {
    return amount
      .multiply(BigDecimal.valueOf(n))
      .divide(BigDecimal.valueOf(d), 2, RoundingMode.HALF_UP);
  }

  static Totals compute(
    Terms t,
    int days,
    int eligible,
    int overtimeMinutes,
    List<Item> changes
  ) {
    require(
      days > 0 && eligible > 0 && eligible <= days && overtimeMinutes >= 0,
      "Invalid work period"
    );
    var values = new EnumMap<Category, BigDecimal>(Category.class);
    for (var c : Category.values()) values.put(c, BigDecimal.ZERO.setScale(2));
    for (var item : changes)
      values.merge(
        item.category,
        item.reverses == null ? item.amount : item.amount.negate(),
        BigDecimal::add
      );
    var hours = values.get(Category.UnpaidHours);
    require(
      hours.signum() >= 0 &&
        hours.compareTo(BigDecimal.valueOf(eligible * 8L)) <= 0,
      "Unpaid hours exceed eligible time"
    );
    var base = t.basic.add(t.housing).add(t.allowances);
    var fixed = ratio(base, eligible, days);
    var loss = base
      .multiply(hours)
      .divide(BigDecimal.valueOf(days * 8L), 2, RoundingMode.HALF_UP);
    var overtime = ratio(t.overtimeRate, overtimeMinutes, 60);
    var variable = values
      .get(Category.Bonus)
      .add(values.get(Category.Incentive))
      .add(values.get(Category.Arrears));
    var gross = fixed.subtract(loss).add(overtime).add(variable);
    var reimbursement = values.get(Category.Reimbursement);
    var deductions = ratio(t.employeeContribution, eligible, days)
      .add(values.get(Category.Deduction))
      .add(values.get(Category.Loan))
      .add(values.get(Category.Advance));
    var employer = ratio(t.employerContribution, eligible, days);
    var net = gross.add(reimbursement).subtract(deductions);
    require(
      net.signum() >= 0,
      "Negative net. Review adjustments before saving."
    );
    return new Totals(
      fixed,
      loss,
      overtime,
      variable,
      reimbursement,
      gross,
      deductions,
      employer,
      gross.add(employer),
      net
    );
  }
}
