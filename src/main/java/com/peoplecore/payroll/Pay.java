package com.peoplecore.payroll;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record Pay(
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
  public BigDecimal net() {
    return basic.add(allowances).subtract(deductions);
  }
}
