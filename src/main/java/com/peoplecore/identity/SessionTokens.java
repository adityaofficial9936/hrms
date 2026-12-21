package com.peoplecore.identity;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.security.*;
import java.time.*;
import java.util.*;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;

@Component
@Profile("shared")
class SessionTokens {

  private final NimbusJwtEncoder encoder;
  private final NimbusJwtDecoder decoder;
  private final SecureRandom random = new SecureRandom();

  SessionTokens(@Value("${JWT_SECRET}") String secret) {
    byte[] key = Base64.getDecoder().decode(secret);
    if (key.length < 32) throw new IllegalStateException(
      "Provide at least 32 random signing bytes"
    );
    var signing = new SecretKeySpec(key, "HmacSHA256");
    encoder = new NimbusJwtEncoder(new ImmutableSecret<>(signing));
    decoder = NimbusJwtDecoder.withSecretKey(signing)
      .macAlgorithm(MacAlgorithm.HS256)
      .build();
    decoder.setJwtValidator(
      JwtValidators.createDefaultWithIssuer("peoplecore")
    );
  }

  String issue(UUID session, UUID tenant) {
    Instant now = Instant.now();
    var claims = JwtClaimsSet.builder()
      .issuer("peoplecore")
      .audience(List.of("workspace"))
      .subject(session.toString())
      .claim("tenant", tenant.toString())
      .issuedAt(now)
      .expiresAt(now.plusSeconds(300))
      .build();
    return encoder
      .encode(
        JwtEncoderParameters.from(
          JwsHeader.with(MacAlgorithm.HS256).build(),
          claims
        )
      )
      .getTokenValue();
  }

  Jwt decode(String raw) {
    var jwt = decoder.decode(raw);
    if (
      !jwt.getAudience().contains("workspace") ||
      !jwt.getExpiresAt().isAfter(Instant.now())
    ) throw new JwtException("Expired");
    return jwt;
  }

  String secret() {
    byte[] value = new byte[32];
    random.nextBytes(value);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
  }

  static String digest(String value) {
    try {
      return HexFormat.of().formatHex(
        MessageDigest.getInstance("SHA-256").digest(
          value.getBytes(java.nio.charset.StandardCharsets.UTF_8)
        )
      );
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
