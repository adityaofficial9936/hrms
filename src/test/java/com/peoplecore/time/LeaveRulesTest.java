package com.peoplecore.time;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class LeaveRulesTest {

  @Test
  void accrualBeginsAfterBothJoiningAndActivation() {
    var p = new LeaveService.Policy(
      null,
      "Flex",
      LocalDate.of(2026, 3, 1),
      12,
      0,
      true,
      true,
      false,
      false
    );
    LocalDate june = LocalDate.of(2026, 6, 1);
    assertEquals(
      4 * 480,
      LeaveService.earned(p, june, LocalDate.of(2025, 1, 1))
    );
    assertEquals(
      2 * 480,
      LeaveService.earned(p, june, LocalDate.of(2026, 5, 20))
    );
    assertEquals(0, LeaveService.earned(p, june, LocalDate.of(2026, 7, 1)));
    assertEquals(
      12 * 480,
      LeaveService.earned(p, LocalDate.of(2027, 12, 1), june)
    );
  }
}
