package com.peoplecore.identity;

import static org.springframework.http.HttpStatus.*;

import java.security.SecureRandom;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("shared")
class AccountService {

  private final JdbcTemplate db;
  private final BCryptPasswordEncoder encoder;
  private final SessionTokens tokens;
  private final JavaMailSender mail;
  private final String sender;
  private final CompanyScope scope;
  private final SecureRandom random = new SecureRandom();
  private final String dummy;
  private final Authenticator authenticator;

  AccountService(
    JdbcTemplate db,
    BCryptPasswordEncoder encoder,
    SessionTokens tokens,
    JavaMailSender mail,
    @Value("${SMTP_FROM:${spring.mail.username}}") String sender,
    CompanyScope scope,
    Authenticator authenticator
  ) {
    this.authenticator = authenticator;
    this.db = db;
    this.encoder = encoder;
    this.tokens = tokens;
    this.mail = mail;
    this.sender = sender;
    this.scope = scope;
    dummy = encoder.encode(tokens.secret());
  }

  record Ticket(
    String accessToken,
    String refresh,
    UUID company,
    UUID session
  ) {}

  record Company(UUID id, String name, String slug) {}

  List<Company> companies(UUID account) {
    return db.query(
      "select c.id,c.name,c.slug from companies c join memberships m on c.id=m.tenant_id where account_id=? and m.active and c.active order by c.slug",
      (rs, i) ->
        new Company(
          rs.getObject(1, UUID.class),
          rs.getString(2),
          rs.getString(3)
        ),
      account
    );
  }

  @Transactional
  public UUID challenge(String input, String password, String purpose) {
    UUID challenge = UUID.randomUUID();
    String email = input.trim().toLowerCase(Locale.ROOT);
    var rows = db.queryForList(
      "select *,coalesce(locked_until>now(),false) as locked from accounts where email=? for update",
      email
    );
    var row = rows.isEmpty() ? Map.<String, Object>of() : rows.getFirst();
    UUID account = (UUID) row.get("id");
    boolean verified = Boolean.TRUE.equals(row.get("verified"));
    boolean valid = encoder.matches(
      Objects.toString(password, ""),
      verified ? (String) row.get("password_hash") : dummy
    );
    if (
      account == null ||
      Boolean.TRUE.equals(row.get("locked")) ||
      companies(account).isEmpty()
    ) return challenge;
    if (purpose.equals("login") && (!valid || !verified)) {
      failure(account);
      return challenge;
    }
    if (
      (purpose.equals("activate") && verified) ||
      (purpose.equals("reset") && !verified)
    ) return challenge;
    if (
      db.queryForObject(
        "select count(*) from challenges where account_id=? and purpose=? and expires>now()+interval '4 minutes'",
        Integer.class,
        account,
        purpose
      ) > 0
    ) return challenge;
    String code = String.format(Locale.ROOT, "%08d", random.nextInt(100000000));
    db.update(
      """
      insert into challenges(id,account_id,purpose,digest,expires) values(?,?,?,?,now()+interval '5 minutes')
      on conflict(account_id,purpose) do update set id=excluded.id,digest=excluded.digest,attempts=0,expires=excluded.expires
      """,
      challenge,
      account,
      purpose,
      encoder.encode(code)
    );
    var msg = new SimpleMailMessage();
    msg.setTo(email);
    msg.setFrom(sender);
    msg.setSubject("PeopleCore · " + purpose);
    msg.setText(
      "Your PeopleCore " +
        purpose +
        " code is " +
        code +
        ". It expires in five minutes. Never share this code."
    );
    mail.send(msg);
    scope.event(account, null, "CODE_SENT");
    return challenge;
  }

  private void failure(UUID account) {
    db.update(
      "update accounts set failures=(failures+1)%5,locked_until=case when failures>=4 then now()+interval '15 minutes' else locked_until end where id=?",
      account
    );
    scope.event(account, null, "AUTH_FAILED");
  }

  @Transactional
  public Ticket verify(
    UUID challenge,
    String code,
    String password,
    String otp,
    String device
  ) {
    var rows = db.queryForList(
      """
      select c.account_id,c.digest,c.purpose,a.authenticator from accounts a join challenges c on a.id=c.account_id
      where c.id=? and c.expires>now() and c.attempts<5 and (a.locked_until is null or a.locked_until<=now()) for update of a,c
      """,
      challenge
    );
    if (rows.isEmpty()) return null;
    var row = rows.getFirst();
    var account = (UUID) row.get("account_id");
    if (
      !encoder.matches(code, (String) row.get("digest")) ||
      (row.get("authenticator") != null &&
        !authenticator.consume(account, (String) row.get("authenticator"), otp))
    ) {
      db.update(
        "update challenges set attempts=attempts+1 where id=?",
        challenge
      );
      failure(account);
      return null;
    }
    if (!row.get("purpose").equals("login")) {
      validatePassword(password);
      db.update(
        "update accounts set verified=true,password_hash=? where id=?",
        encoder.encode(password),
        account
      );
      revokeAll(account);
    }
    db.update("delete from challenges where account_id=?", account);
    db.update(
      "update accounts set failures=0,locked_until=null where id=?",
      account
    );
    var available = companies(account);
    if (available.isEmpty()) return null;
    return create(account, available.getFirst().id(), device);
  }

  static void validatePassword(String password) {
    if (
      password == null ||
      password.length() < 14 ||
      password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72
    ) throw new ResponseStatusException(
      BAD_REQUEST,
      "Use at least 14 characters and at most 72 bytes."
    );
  }

  private Ticket create(UUID account, UUID tenant, String device) {
    UUID session = UUID.randomUUID();
    db.update(
      "insert into login_sessions(id,account_id,tenant_id,expires,device) values(?,?,?,now()+interval '8 hours',left(?,120))",
      session,
      account,
      tenant,
      device
    );
    scope.event(account, tenant, "SESSION_CREATED");
    return rotate(session, tenant);
  }

  private Ticket rotate(UUID session, UUID tenant) {
    String key = tokens.secret();
    db.update(
      "insert into refresh_keys(digest,session_id) values(?,?)",
      SessionTokens.digest(key),
      session
    );
    return new Ticket(tokens.issue(session, tenant), key, tenant, session);
  }

  @Transactional
  public Ticket refresh(String key) {
    var rows = db.queryForList(
      """
      select s.id,s.account_id,s.tenant_id,r.spent from refresh_keys r join login_sessions s on s.id=r.session_id
      where r.digest=? and not s.revoked and s.expires>now() for update of s,r
      """,
      SessionTokens.digest(key)
    );
    if (rows.isEmpty()) return null;
    var row = rows.getFirst();
    UUID session = (UUID) row.get("id"),
      account = (UUID) row.get("account_id"),
      tenant = (UUID) row.get("tenant_id");
    if (Boolean.TRUE.equals(row.get("spent"))) {
      revoke(account, session);
      scope.event(account, tenant, "REFRESH_REPLAY");
      return null;
    }
    scope.resolve(session, tenant);
    db.update(
      "update refresh_keys set spent=true where digest=?",
      SessionTokens.digest(key)
    );
    return rotate(session, tenant);
  }

  @Transactional
  public Ticket switchCompany(
    CompanyScope.Grant grant,
    UUID tenant,
    String device
  ) {
    if (
      companies(grant.account())
        .stream()
        .noneMatch(c -> c.id().equals(tenant))
    ) {
      scope.event(grant.account(), grant.company(), "SWITCH_DENIED");
      return null;
    }
    if (!revoke(grant.account(), grant.session())) return null;
    return create(grant.account(), tenant, device);
  }

  boolean revoke(UUID account, UUID session) {
    return (
      db.update(
        "update login_sessions set revoked=true where account_id=? and id=? and not revoked",
        account,
        session
      ) == 1
    );
  }

  void revokeAll(UUID account) {
    db.update(
      "update login_sessions set revoked=true where account_id=? and not revoked",
      account
    );
    db.update("delete from challenges where account_id=?", account);
    scope.event(account, null, "REVOKED_ALL");
  }
}
