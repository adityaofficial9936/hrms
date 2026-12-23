package com.peoplecore.identity;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationInfoService;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;

class SharedValidationTest {

  @Test
  void neverMigratesOrAcceptsAnUnexpectedVersion() {
    var flyway = mock(Flyway.class);
    var info = mock(MigrationInfoService.class);
    var migration = mock(MigrationInfo.class);
    when(flyway.info()).thenReturn(info);
    when(info.current()).thenReturn(migration);
    when(info.applied()).thenReturn(new MigrationInfo[37]);
    when(info.pending()).thenReturn(new MigrationInfo[0]);
    var strategy = new SharedValidation().validateSharedSchema();
    for (String version : new String[] { "36", "38" }) {
      when(migration.getVersion()).thenReturn(
        MigrationVersion.fromVersion(version)
      );
      assertThrows(IllegalStateException.class, () -> strategy.migrate(flyway));
    }
    when(migration.getVersion()).thenReturn(MigrationVersion.fromVersion("37"));
    strategy.migrate(flyway);
    when(info.pending()).thenReturn(new MigrationInfo[] { migration });
    assertThrows(IllegalStateException.class, () -> strategy.migrate(flyway));
    verify(flyway, times(4)).validate();
    verify(flyway, never()).migrate();
    verify(flyway, never()).clean();
  }
}
