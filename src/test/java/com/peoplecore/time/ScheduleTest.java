package com.peoplecore.time;

import static org.junit.jupiter.api.Assertions.*;

import java.time.*;
import org.junit.jupiter.api.Test;

class ScheduleTest {

  @Test
  void nightAcrossClockChanges() {
    var zone = ZoneId.of("America/New_York");
    for (var date : new String[] { "2026-03-07", "2026-10-31" }) {
      var day = LocalDate.parse(date);
      var shift = Schedule.shift(
        day,
        LocalTime.of(22, 0),
        LocalTime.of(6, 0),
        zone,
        10,
        30,
        false
      );
      assertEquals(date.contains("03") ? 390 : 510, shift.target());
      var totals = Timekeeping.calculate(
        shift,
        shift.start().plusSeconds(900),
        shift.end().minusSeconds(300),
        shift.target() / 2,
        false
      );
      assertEquals(5, totals.late());
      assertEquals(5, totals.early());
      assertEquals("Half", totals.credit());
      assertEquals(
        60,
        Timekeeping.calculate(
          shift,
          shift.start(),
          shift.end().plusSeconds(3600),
          shift.target() + 60,
          false
        ).extra()
      );
    }
    for (String wall : new String[] { "2026-03-08T02:30", "2026-11-01T01:30" })
      assertThrows(
        org.springframework.web.server.ResponseStatusException.class,
        () -> Schedule.resolve(LocalDateTime.parse(wall), zone)
      );
  }
}
