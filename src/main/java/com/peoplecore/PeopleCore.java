package com.peoplecore;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.*;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.filter.OncePerRequestFilter;

@SpringBootApplication
@EnableMethodSecurity
@RestController
public class PeopleCore {

  public static void main(String[] args) {
    TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
    SpringApplication.run(PeopleCore.class, args);
  }

  @Bean
  BCryptPasswordEncoder encoder() {
    return new BCryptPasswordEncoder(12);
  }

  @Bean
  @Profile("!shared")
  UserDetailsService users(JdbcTemplate db) {
    return email ->
      db
        .query(
          "select * from employees where email=? and active=true and not exists(select 1 from departures x where x.employee=employees.id and x.cutoff<=current_timestamp)",
          (rs, i) ->
            User.withUsername(rs.getString("email"))
              .password(rs.getString("password_hash"))
              .roles(rs.getString("access_role"))
              .build(),
          email.trim().toLowerCase(Locale.ROOT)
        )
        .stream()
        .findFirst()
        .orElseThrow(() -> new UsernameNotFoundException("Unknown account"));
  }

  @org.springframework.beans.factory.annotation.Autowired
  Environment env;

  @GetMapping("/api/v1/session")
  Map<String, Object> session(CsrfToken token) {
    return Map.of(
      "csrf",
      token.getToken(),
      "demo",
      env.matchesProfiles("demo"),
      "shared",
      env.matchesProfiles("shared")
    );
  }

  @Bean
  @Profile("!shared")
  SecurityFilterChain chain(
    HttpSecurity http,
    com.peoplecore.foundation.ApiErrors errors,
    JdbcTemplate db
  ) throws Exception {
    return http
      .csrf(c -> c.ignoringRequestMatchers("/api/v1/integrations/receipt"))
      .authorizeHttpRequests(a ->
        a
          .requestMatchers(
            "/",
            "/index.html",
            "/manifest.webmanifest",
            "/icon.svg",
            "/sw.js",
            "/offline.html",
            "/actuator/health/liveness",
            "/actuator/health/readiness",
            "/assets/**",
            "/api/v1/session",
            "/api/v1/integrations/receipt",
            "/api/v1/integrations/status",
            "/api/v1/careers",
            "/api/v1/careers/portal",
            "/api/v1/careers/documents",
            "/error"
          )
          .permitAll()
          .requestMatchers("/v3/api-docs/**")
          .hasRole("ADMIN")
          .anyRequest()
          .authenticated()
      )
      .exceptionHandling(e ->
        e
          .authenticationEntryPoint((q, r, x) ->
            errors.write(q, r, 401, "Sign in required.")
          )
          .accessDeniedHandler((q, r, x) ->
            errors.write(q, r, 403, "Access denied or session expired.")
          )
      )
      .formLogin(f ->
        f
          .loginProcessingUrl("/api/v1/auth/login")
          .successHandler((q, r, a) -> {
            db.update(
              "insert into audit(actor,event) values(?,?)",
              a.getName(),
              "Signed in"
            );
            r.setStatus(204);
          })
          .failureHandler((q, r, x) ->
            errors.write(q, r, 401, "Email or password incorrect.")
          )
      )
      .logout(l ->
        l
          .logoutUrl("/api/v1/auth/logout")
          .logoutSuccessHandler((q, r, a) -> r.setStatus(204))
      )
      .headers(h ->
        h.contentSecurityPolicy(p ->
          p.policyDirectives(
            "default-src 'self'; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'"
          )
        )
      )
      .addFilterBefore(
        new OncePerRequestFilter() {
          record Window(long minute, String ip) {}

          final Map<Window, Integer> hits = new ConcurrentHashMap<>();

          protected void doFilterInternal(
            HttpServletRequest q,
            HttpServletResponse r,
            FilterChain c
          ) throws java.io.IOException, ServletException {
            var auth =
              org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            if (
              auth != null &&
              auth.isAuthenticated() &&
              q.getRequestURI().startsWith("/api/") &&
              Boolean.TRUE.equals(
                db.queryForObject(
                  "select exists(select 1 from employees e join departures x on x.employee=e.id where e.email=? and x.cutoff<=current_timestamp)",
                  Boolean.class,
                  auth.getName()
                )
              )
            ) {
              var session = q.getSession(false);
              if (session != null) session.invalidate();
              org.springframework.security.core.context.SecurityContextHolder.clearContext();
              r.setStatus(403);
              return;
            }
            if (
              q.getMethod().equals("POST") &&
              (q.getServletPath().contains("/auth/login") ||
                q.getServletPath().contains("/careers"))
            ) {
              long m = System.currentTimeMillis() / 60000;
              hits.keySet().removeIf(k -> k.minute() < m);
              if (
                hits.merge(new Window(m, q.getRemoteAddr()), 1, Integer::sum) >
                12
              ) {
                errors.write(
                  q,
                  r,
                  429,
                  "Too many requests. Try again in a minute."
                );
                return;
              }
            }
            c.doFilter(q, r);
          }
        },
        UsernamePasswordAuthenticationFilter.class
      )
      .build();
  }

  @Bean
  @Profile("!shared")
  ApplicationRunner setup(
    JdbcTemplate db,
    Environment env,
    BCryptPasswordEncoder encoder
  ) {
    return args -> {
      if (
        db.queryForObject("select count(*) from employees", Integer.class) > 0
      ) return;
      boolean demo = env.matchesProfiles("demo");
      String password = demo
        ? "PeopleCore-demo"
        : env.getRequiredProperty("ADMIN_PASSWORD");
      if (
        password.length() < 14 || password.getBytes().length > 72
      ) throw new IllegalArgumentException(
        "Admin password must be 14–72 bytes"
      );
      db.update("insert into departments(name) values('People')");
      db.update(
        "insert into employees(name,email,department,title,joined,access_role,password_hash) values(?,?,'People','HR Director',?,'ADMIN',?)",
        demo ? "Aditya Yadav" : "Administrator",
        demo
          ? "admin@example.test"
          : env
              .getRequiredProperty("ADMIN_EMAIL")
              .trim()
              .toLowerCase(Locale.ROOT),
        LocalDate.now().minusYears(2),
        encoder.encode(password)
      );
      if (demo) Demo.seed(db);
    };
  }
}
