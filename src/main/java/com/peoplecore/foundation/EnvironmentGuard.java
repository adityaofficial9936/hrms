package com.peoplecore.foundation;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;

public final class EnvironmentGuard
  implements EnvironmentPostProcessor, Ordered
{

  public int getOrder() {
    return Ordered.LOWEST_PRECEDENCE;
  }

  @Override
  public void postProcessEnvironment(
    ConfigurableEnvironment env,
    SpringApplication app
  ) {
    var profiles = env.getActiveProfiles();
    if (profiles.length > 1) throw new IllegalStateException(
      "Select one environment profile"
    );
    String url = required(env, "spring.datasource.url");
    if (env.matchesProfiles("demo")) {
      if (
        !url.equals(
          "jdbc:h2:file:./data/demo;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE"
        ) ||
        !"127.0.0.1".equals(env.getProperty("server.address"))
      ) throw new IllegalStateException(
        "Demo requires the local H2 file and loopback"
      );
      return;
    }
    if (env.matchesProfiles("test") && url.startsWith("jdbc:h2:mem:")) return;
    if (!url.startsWith("jdbc:postgresql://")) throw new IllegalStateException(
      "PostgreSQL required"
    );
    required(env, "spring.datasource.username");
    required(env, "spring.datasource.password");
    if (env.matchesProfiles("shared")) {
      for (String key : java.util.List.of(
        "MIGRATION_USER",
        "MIGRATION_PASSWORD",
        "SMTP_HOST",
        "SMTP_USER",
        "SMTP_PASSWORD",
        "JWT_SECRET",
        "MFA_KEY",
        "MFA_SALT"
      ))
        required(env, key);
      if (
        !"peoplecore_app".equals(
          env.getProperty("spring.datasource.username")
        ) ||
        "peoplecore_app".equals(env.getProperty("spring.flyway.user")) ||
        !url.equals(env.getProperty("spring.flyway.url")) ||
        !env.getProperty(
          "server.servlet.session.cookie.secure",
          Boolean.class,
          false
        ) ||
        (!url.matches("jdbc:postgresql://127[.]0[.]0[.]1:[0-9]+/[^?]+") &&
          !url.matches(".*[?&]sslmode=verify-full(&.*)?"))
      ) throw new IllegalStateException(
        "Shared mode requires separate database roles, secure cookies and a local or TLS database"
      );
    }
    if (env.matchesProfiles("dev | prod | staging")) required(
      env,
      "spring.data.redis.password"
    );
    if (env.matchesProfiles("prod | staging")) {
      required(env, "spring.data.redis.host");
      if (
        !env.getProperty(
          "server.servlet.session.cookie.secure",
          Boolean.class,
          false
        ) ||
        !env.getProperty(
          "spring.data.redis.ssl.enabled",
          Boolean.class,
          false
        ) ||
        !url.matches(".*[?&]sslmode=verify-full(&.*)?")
      ) throw new IllegalStateException(
        "Secure cookies and verified database and Redis TLS required"
      );
    }
  }

  private static String required(ConfigurableEnvironment env, String key) {
    String value = env.getRequiredProperty(key);
    if (value.isBlank()) throw new IllegalStateException(
      "Missing setting " + key
    );
    return value;
  }
}
