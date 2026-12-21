package com.peoplecore.identity;

import static org.springframework.http.HttpStatus.*;

import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.secret.DefaultSecretGenerator;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.encrypt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("shared")
class Authenticator {

  private final JdbcTemplate db;
  private final BCryptPasswordEncoder encoder;
  private final CompanyScope scope;
  private final TextEncryptor cipher;

  Authenticator(
    JdbcTemplate db,
    BCryptPasswordEncoder encoder,
    CompanyScope scope,
    @Value("${MFA_KEY}") String key,
    @Value("${MFA_SALT}") String salt,
    @Value("${JWT_SECRET}") String signing
  ) {
    if (
      key.equals(signing) ||
      Base64.getDecoder().decode(key).length < 32 ||
      salt.length() < 32
    ) throw new IllegalStateException("Independent MFA key and salt required");
    this.db = db;
    this.encoder = encoder;
    this.scope = scope;
    this.cipher = Encryptors.delux(key, salt);
  }

  @Transactional
  public String begin(CompanyScope.Grant g, String password) {
    var row = db.queryForMap(
      "select password_hash,authenticator from accounts where id=? for update",
      g.account()
    );
    if (
      row.get("authenticator") != null ||
      !encoder.matches(password, (String) row.get("password_hash"))
    ) throw new ResponseStatusException(FORBIDDEN);
    String secret = new DefaultSecretGenerator().generate();
    db.update(
      "update accounts set pending_authenticator=?,setup_expires=now()+interval '5 minutes' where id=?",
      cipher.encrypt(secret),
      g.account()
    );
    return secret;
  }

  @Transactional
  public void finish(CompanyScope.Grant g, String code) {
    var rows = db.queryForList(
      "select pending_authenticator from accounts where id=? and authenticator is null and setup_expires>now() for update",
      String.class,
      g.account()
    );
    if (
      rows.isEmpty() || !consume(g.account(), rows.getFirst(), code)
    ) throw new ResponseStatusException(
      BAD_REQUEST,
      "Enter a current authenticator code."
    );
    db.update(
      "update accounts set authenticator=pending_authenticator,pending_authenticator=null,setup_expires=null where id=?",
      g.account()
    );
    db.update(
      "update login_sessions set revoked=true where account_id=? and id<>?",
      g.account(),
      g.session()
    );
    db.update("delete from challenges where account_id=?", g.account());
    scope.event(g.account(), g.company(), "AUTHENTICATOR_ENABLED");
  }

  boolean consume(UUID account, String encrypted, String input) {
    if (input == null || !input.matches("[0-9]{6}")) return false;
    long now = Instant.now().getEpochSecond() / 30;
    String secret = cipher.decrypt(encrypted);
    for (long step : new long[] { now, now - 1, now + 1 }) {
      try {
        var expected = new DefaultCodeGenerator().generate(secret, step);
        if (
          MessageDigest.isEqual(
            expected.getBytes(StandardCharsets.US_ASCII),
            input.getBytes(StandardCharsets.US_ASCII)
          )
        ) return (
          db.update(
            "update accounts set last_step=? where id=? and last_step<?",
            step,
            account,
            step
          ) == 1
        );
      } catch (dev.samstevens.totp.exceptions.CodeGenerationException ex) {
        throw new IllegalStateException("Authenticator unavailable");
      }
    }
    return false;
  }
}
