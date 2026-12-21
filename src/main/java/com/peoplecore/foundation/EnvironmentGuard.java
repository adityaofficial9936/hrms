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
