package com.peoplecore.identity;

import static org.springframework.http.HttpStatus.*;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Profile("shared")
@RestController
@RequestMapping("/api/v1")
class AccountApi {

  private final AccountService service;
  private final JdbcTemplate db;
  private final CompanyScope scope;
  private final Authenticator authenticator;

  AccountApi(
    AccountService service,
    JdbcTemplate db,
    CompanyScope scope,
    Authenticator authenticator
  ) {
    this.authenticator = authenticator;
    this.service = service;
    this.db = db;
    this.scope = scope;
  }

  record Login(
    @Email @NotBlank @Size(max = 150) String username,
    @Size(max = 72) String password,
    @NotNull @Pattern(regexp = "login|reset|activate") String purpose
  ) {}

  record Verify(
    @NotNull UUID challenge,
    @NotNull @Pattern(regexp = "[0-9]{8}") String code,
    @Size(max = 6) String otp,
    @Size(max = 72) String password
  ) {}

  record Switch(@NotNull UUID company) {}

  record Token(String accessToken, UUID company, UUID session) {}

  record Setup(@NotBlank @Size(max = 72) String password) {}

  record Confirm(@NotBlank @Pattern(regexp = "[0-9]{6}") String otp) {}

  @PostMapping("/auth/authenticator")
  Map<String, String> setup(
    @AuthenticationPrincipal CompanyScope.Grant g,
    @Valid @RequestBody Setup setup
  ) {
    return Map.of("secret", authenticator.begin(g, setup.password));
  }

  @PostMapping("/auth/confirm")
  void confirm(
    @AuthenticationPrincipal CompanyScope.Grant g,
    @Valid @RequestBody Confirm input
  ) {
    authenticator.finish(g, input.otp);
  }

  @GetMapping("/auth/history")
  List<Map<String, Object>> history(
    @AuthenticationPrincipal CompanyScope.Grant g
  ) {
    return db.queryForList(
      "select created,action from security_events where account_id=? and (tenant_id is null or tenant_id=?) order by id desc limit 25",
      g.account(),
      g.company()
    );
  }

  @PostMapping("/auth/login")
  Map<String, UUID> login(@Valid @RequestBody Login data) {
    return Map.of(
      "challenge",
      service.challenge(data.username, data.password, data.purpose)
    );
  }

  @PostMapping("/auth/verify")
  Token verify(
    @Valid @RequestBody Verify data,
    @RequestHeader(
      value = "User-Agent",
      defaultValue = "Browser"
    ) String device,
    HttpServletResponse response
  ) {
    return result(
      service.verify(
        data.challenge,
        data.code,
        data.password,
        data.otp,
        device
      ),
      response
    );
  }

  @PostMapping("/auth/refresh")
  Token refresh(
    @CookieValue(name = "__Host-pc", defaultValue = "") String key,
    HttpServletResponse response
  ) {
    return result(service.refresh(key), response);
  }

  @GetMapping("/memberships")
  List<AccountService.Company> companies(
    @AuthenticationPrincipal CompanyScope.Grant g
  ) {
    return service.companies(g.account());
  }

  @PostMapping("/sessions/switch")
  Token change(
    @AuthenticationPrincipal CompanyScope.Grant g,
    @Valid @RequestBody Switch data,
    @RequestHeader(
      value = "User-Agent",
      defaultValue = "Browser"
    ) String device,
    HttpServletResponse response
  ) {
    var ticket = service.switchCompany(g, data.company, device);
    if (ticket == null) throw new ResponseStatusException(
      FORBIDDEN,
      "Company unavailable."
    );
    return result(ticket, response);
  }

  @GetMapping("/sessions")
  List<Map<String, Object>> sessions(
    @AuthenticationPrincipal CompanyScope.Grant g
  ) {
    return db.queryForList(
      "select id,device,created,expires,id=? as current_session from login_sessions where account_id=? and not revoked and expires>now() order by created desc",
      g.session(),
      g.account()
    );
  }

  @DeleteMapping("/sessions/{id}")
  @Transactional
  void revoke(
    @AuthenticationPrincipal CompanyScope.Grant g,
    @PathVariable UUID id
  ) {
    if (!service.revoke(g.account(), id)) throw new ResponseStatusException(
      NOT_FOUND
    );
    scope.event(g.account(), g.company(), "SESSION_REVOKED");
  }

  @PostMapping({ "/auth/logout", "/auth/logout-all" })
  @Transactional
  void logout(
    @AuthenticationPrincipal CompanyScope.Grant g,
    jakarta.servlet.http.HttpServletRequest request,
    HttpServletResponse response
  ) {
    if (request.getServletPath().endsWith("logout-all")) service.revokeAll(
      g.account()
    );
    else service.revoke(g.account(), g.session());
    scope.event(g.account(), g.company(), "SIGNED_OUT");
    cookie(response, "", 0);
  }

  private Token result(
    AccountService.Ticket ticket,
    HttpServletResponse response
  ) {
    if (ticket == null) throw new ResponseStatusException(
      UNAUTHORIZED,
      "Code or session invalid. Try again."
    );
    cookie(response, ticket.refresh(), 28800);
    return new Token(ticket.accessToken(), ticket.company(), ticket.session());
  }

  private void cookie(HttpServletResponse response, String value, long ttl) {
    response.addHeader(
      HttpHeaders.SET_COOKIE,
      ResponseCookie.from("__Host-pc", value)
        .secure(true)
        .httpOnly(true)
        .sameSite("Strict")
        .path("/")
        .maxAge(ttl)
        .build()
        .toString()
    );
  }
}
