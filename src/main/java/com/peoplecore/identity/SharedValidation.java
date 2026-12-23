package com.peoplecore.identity;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Validate an already migrated shared database without applying schema changes. */
@Configuration(proxyBeanMethods = false)
@Profile("shared")
@ConditionalOnProperty(name = "peoplecore.validate-only", havingValue = "true")
class SharedValidation {

  @Bean
  FlywayMigrationStrategy validateSharedSchema() {
    return flyway -> {
      flyway.validate();
      var info = flyway.info();
      if (
        info.current() == null ||
        !"37".equals(info.current().getVersion().toString()) ||
        info.applied().length != 37 ||
        info.pending().length != 0
      ) {
        throw new IllegalStateException(
          "Expected shared schema V37 with no pending migrations"
        );
      }
    };
  }
}
