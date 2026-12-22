package com.peoplecore.payroll;

import static com.peoplecore.payroll.PayrollMath.*;
import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class PayrollMathTest {

  BigDecimal n(String v) {
    return new BigDecimal(v);
  }

  Item item(Category c, String v) {
    return new Item(UUID.randomUUID(), c, n(v), null);
  }

  @Test
  void golden() {
    var t = new Terms(
      n("2000"),
      n("600"),
      n("400"),
      n("60"),
      n("120"),
      n("21.33")
    );
    var totals = compute(
      t,
      30,
      15,
      30,
      List.of(
        item(Category.Arrears, "250"),
        item(Category.UnpaidHours, "4"),
        item(Category.Reimbursement, "100"),
        item(Category.Loan, "40")
      )
    );
    assertEquals(n("1500.00"), totals.fixed());
    assertEquals(n("50.00"), totals.loss());
    assertEquals(n("10.67"), totals.overtime());
    assertEquals(n("1710.67"), totals.gross());
    assertEquals(n("70.00"), totals.deductions());
    assertEquals(n("1770.67"), totals.cost());
    assertEquals(n("1740.67"), totals.net());
    assertThrows(ResponseStatusException.class, () ->
      compute(t, 30, 1, 0, List.of(item(Category.UnpaidHours, "9")))
    );
    assertThrows(ResponseStatusException.class, () ->
      compute(t, 30, 1, 0, List.of(item(Category.Loan, "900")))
    );
  }
}
