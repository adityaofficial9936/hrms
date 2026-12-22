package com.peoplecore.payroll;

import static com.peoplecore.identity.Access.require;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.*;
import java.time.*;
import java.util.*;

record RuleEvidence(
  @NotBlank @Size(max = 60) String jurisdiction,
  @NotBlank @Size(max = 120) String applicability,
  @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{0,29}") String code,
  @NotBlank @Size(max = 40) String version,
  @NotNull LocalDate starts,
  @NotNull LocalDate ends,
  @NotBlank @Size(max = 240) String source,
  @NotBlank @Size(max = 120) String exampleReference,
  @NotNull
  @PositiveOrZero
  @DecimalMax("100")
  @Digits(integer = 3, fraction = 6)
  BigDecimal percent,
  @NotNull @Pattern(regexp = "HALF_UP|HALF_EVEN|DOWN") String rounding,
  @NotEmpty @Size(max = 50) List<@Valid @NotNull Example> examples
) {
  record Example(
    @NotNull
    @PositiveOrZero
    @Digits(integer = 12, fraction = 2)
    BigDecimal basis,
    @NotNull
    @PositiveOrZero
    @Digits(integer = 12, fraction = 2)
    BigDecimal expected
  ) {}

  void replay() {
    require(!ends.isBefore(starts), "Invalid rule interval");
    for (var e : examples) {
      var result = e.basis
        .multiply(percent)
        .movePointLeft(2)
        .setScale(2, RoundingMode.valueOf(rounding));
      require(
        result.compareTo(e.expected) == 0,
        "Example does not match the proposed rule"
      );
    }
  }
}
