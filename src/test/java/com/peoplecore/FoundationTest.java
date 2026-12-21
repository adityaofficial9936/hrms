package com.peoplecore;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static org.junit.jupiter.api.Assertions.*;

import com.peoplecore.foundation.EnvironmentGuard;
import com.tngtech.archunit.core.importer.*;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class FoundationTest {

  @Test
  void architecture() {
    var classes = new ClassFileImporter()
      .withImportOption(new ImportOption.DoNotIncludeTests())
      .importPackages("com.peoplecore");
    slices()
      .matching("com.peoplecore.(*)..")
      .should()
      .beFreeOfCycles()
      .check(classes);
    for (String name : java.util.List.of(
      "foundation",
      "people",
      "time",
      "identity",
      "payroll",
      "recruiting"
    )) {
      String pkg = "com.peoplecore." + name;
      noClasses()
        .that()
        .resideOutsideOfPackage(pkg + "..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(
          pkg + ".internal..",
          pkg + ".repository..",
          pkg + ".infrastructure.."
        )
        .check(classes);
    }
  }

  @Test
  void environment() {
    var guard = new EnvironmentGuard();
    var env = new MockEnvironment().withProperty(
      "spring.datasource.url",
      "jdbc:postgresql://localhost/db?sslmode=verify-full"
    );
    env.setActiveProfiles("prod");
    assertThrows(IllegalStateException.class, () ->
      guard.postProcessEnvironment(env, null)
    );
    env
      .withProperty("spring.datasource.username", "local")
      .withProperty("spring.datasource.password", "test")
      .withProperty("server.servlet.session.cookie.secure", "true")
      .withProperty("spring.data.redis.ssl.enabled", "true")
      .withProperty("spring.data.redis.host", "localhost");
    assertThrows(IllegalStateException.class, () ->
      guard.postProcessEnvironment(env, null)
    );
    env.withProperty("spring.data.redis.password", "test");
    assertDoesNotThrow(() -> guard.postProcessEnvironment(env, null));
    env.setActiveProfiles("prod", "demo");
    assertThrows(IllegalStateException.class, () ->
      guard.postProcessEnvironment(env, null)
    );
    env.setActiveProfiles("demo");
    assertThrows(IllegalStateException.class, () ->
      guard.postProcessEnvironment(env, null)
    );
  }
}
