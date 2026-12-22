package com.peoplecore.identity;

import com.peoplecore.foundation.ApiErrors;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.server.ResponseStatusException;

@Configuration
@Profile("shared")
class SharedSecurity {

  @Bean
  @org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization
  SecurityFilterChain shared(
    HttpSecurity http,
    SessionTokens tokens,
    CompanyScope scope,
    ApiErrors errors,
    JdbcTemplate db
  ) throws Exception {
    if (
      !Boolean.TRUE.equals(
        db.queryForObject(
          """
          select current_user='peoplecore_app' and not rolsuper and not rolbypassrls and not rolcreaterole
          and not exists(select from pg_auth_members where member=pg_roles.oid)
          from pg_roles where rolname=current_user
          """,
          Boolean.class
        )
      )
    ) throw new IllegalStateException("Restricted runtime login required");
    Integer protectedTables = db.queryForObject(
      """
      select count(*) from pg_class c join pg_namespace n on c.relnamespace=n.oid
      where n.nspname='public' and relname in
      ('departments','employees','applications','jobs','leaves','reviews','payroll','attendance','audit','organization_settings','org_items','employment_history','profile_changes','personnel_records','flow_rules','flow_requests','flow_tasks','flow_events','notices','notice_attempts','hiring_events','interview_rounds','assessment_bank','test_attempts','hiring_offers','hiring_agencies','private_documents','document_events','joining_templates','joining_plans','joining_tasks','calendar_dates','roster','clock_sessions','time_changes','time_cutoffs','leave_policies','leave_ledger','pay_rules','pay_terms','pay_changes','pay_checks','pay_previews','review_cycles','appraisals','review_goals','evaluations','courses','enrollments','clients','projects','project_members','project_tasks','work_entries','expense_types','claims','reimbursements','assets','asset_events','support_cases','case_messages','community_posts','pulse_polls','participation','departures','benefit_plans','benefit_choices','staffing_targets','successors','report_snapshots','report_subscriptions','subscriptions','billing_invoices','billing_events','support_requests','support_reads','integration_probes','integration_receipts','status_keys')
      and relrowsecurity and relforcerowsecurity and relowner<>(select oid from pg_roles where rolname=current_user)
      and exists(select from pg_policy where polrelid=c.oid and polname='isolated')
      """,
      Integer.class
    );
    if (
      protectedTables == null || protectedTables != 79
    ) throw new IllegalStateException("Shared database protections missing");
    return http
      .securityContext(c ->
        c.securityContextRepository(
          new org.springframework.security.web.context.NullSecurityContextRepository()
        )
      )
      .requestCache(c -> c.disable())
      .logout(c -> c.disable())
      .csrf(c -> c.ignoringRequestMatchers("/api/v1/integrations/receipt"))
      .authorizeHttpRequests(a ->
        a
          .requestMatchers(
            "/",
            "/assets/**",
            "/index.html",
            "/manifest.webmanifest",
            "/sw.js",
            "/icon.svg",
            "/offline.html",
            "/error",
            "/actuator/health/readiness",
            "/actuator/health/liveness",
            "/api/v1/session",
            "/api/v1/integrations/receipt",
            "/api/v1/integrations/status",
            "/api/v1/careers",
            "/api/v1/careers/portal",
            "/api/v1/careers/documents",
            "/api/v1/auth/login",
            "/api/v1/auth/verify",
            "/api/v1/auth/refresh"
          )
          .permitAll()
          .requestMatchers("/api/v1/employees")
          .access((auth, context) -> {
            String permission = context.getRequest().getMethod().equals("GET")
              ? "directory.read"
              : "people.write";
            return new org.springframework.security.authorization.AuthorizationDecision(
              auth
                .get()
                .getAuthorities()
                .contains(new SimpleGrantedAuthority(permission))
            );
          })
          .requestMatchers("/api/v1/employees/*/deactivate")
          .hasAuthority("people.disable")
          .requestMatchers("/api/v1/employees/*")
          .hasAuthority("people.write")
          .requestMatchers(
            "/api/v1/profiles/*/assignment",
            "/api/v1/profiles/*/records",
            "/api/v1/profiles/changes/**"
          )
          .hasAuthority("people.write")
          .requestMatchers("/api/v1/departments", "/api/v1/organization/**")
          .hasAuthority("organization.write")
          .requestMatchers("/api/v1/jobs/**", "/api/v1/applications/**")
          .hasAuthority("hiring.write")
          .requestMatchers("/api/v1/payroll/**")
          .hasAuthority("payroll.generate")
          .requestMatchers("/api/v1/reviews/**")
          .hasAuthority("reviews.write")
          .requestMatchers(
            "/api/v1/leaves/*/approve",
            "/api/v1/leaves/*/reject"
          )
          .hasAuthority("leave.decide")
          .requestMatchers("/api/v1/**")
          .authenticated()
          .anyRequest()
          .denyAll()
      )
      .exceptionHandling(e ->
        e
          .authenticationEntryPoint((q, r, x) ->
            errors.write(q, r, 401, "Sign in required.")
          )
          .accessDeniedHandler((q, r, x) -> {
            var auth = SecurityContextHolder.getContext().getAuthentication();
            if (
              auth != null &&
              auth.getPrincipal() instanceof CompanyScope.Grant g
            ) scope.event(g.account(), g.company(), "PERMISSION_DENIED");
            errors.write(q, r, 403, "Access denied.");
          })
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
          final Map<String, Integer> limits = new ConcurrentHashMap<>();

          protected void doFilterInternal(
            HttpServletRequest q,
            HttpServletResponse r,
            FilterChain chain
          ) throws java.io.IOException, ServletException {
            String path = q.getServletPath();
            if (
              q.getMethod().equals("POST") &&
              (path.contains("/auth/") || path.contains("/careers"))
            ) {
              String window = System.currentTimeMillis() / 60000 + ":";
              limits.keySet().removeIf(k -> !k.startsWith(window));
              if (
                limits.merge(window + q.getRemoteAddr(), 1, Integer::sum) > 30
              ) {
                errors.write(q, r, 429, "Try again later.");
                return;
              }
            }
            String header = q.getHeader("Authorization");
            if (header != null && header.startsWith("Bearer ")) {
              try {
                var jwt = tokens.decode(header.substring(7));
                var g = scope.resolve(
                  UUID.fromString(jwt.getSubject()),
                  UUID.fromString(jwt.getClaimAsString("tenant"))
                );
                var grants = new ArrayList<SimpleGrantedAuthority>();
                grants.add(new SimpleGrantedAuthority("ROLE_" + g.role()));
                g.permissions().forEach(p ->
                  grants.add(new SimpleGrantedAuthority(p))
                );
                SecurityContextHolder.getContext().setAuthentication(
                  UsernamePasswordAuthenticationToken.authenticated(
                    g,
                    null,
                    grants
                  )
                );
              } catch (
                JwtException
                | IllegalArgumentException
                | ResponseStatusException e
              ) {
                errors.write(q, r, 401, "Session expired.");
                return;
              }
            }
            chain.doFilter(q, r);
          }
        },
        UsernamePasswordAuthenticationFilter.class
      )
      .build();
  }
}
