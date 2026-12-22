package com.peoplecore.integration;

import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class Loopback {

  private final byte[] secret;
  private final int port;
  private final HttpClient client = HttpClient.newBuilder()
    .proxy(HttpClient.Builder.NO_PROXY)
    .followRedirects(HttpClient.Redirect.NEVER)
    .connectTimeout(Duration.ofSeconds(2))
    .build();

  Loopback(
    @Value("${PEOPLECORE_PROBE_SECRET:}") String key,
    @Value("${PEOPLECORE_PROBE_PORT:0}") int port
  ) {
    this.port = port;
    this.secret = key.isBlank() ? new byte[0] : Base64.getDecoder().decode(key);
    if (
      (port != 0 || secret.length != 0) && !configured()
    ) throw new IllegalArgumentException("Invalid probe configuration");
  }

  boolean configured() {
    return port >= 1024 && port <= 65535 && secret.length >= 32;
  }

  private byte[] sign(String kind, String company, String time, String body) {
    try {
      var mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(secret, "HmacSHA256"));
      return mac.doFinal(
        ("v1\n" + kind + "\n" + company + "\n" + time + "\n" + body).getBytes(
          StandardCharsets.UTF_8
        )
      );
    } catch (GeneralSecurityException ex) {
      throw new IllegalStateException("Signing unavailable");
    }
  }

  boolean valid(String company, String time, String body, String signature) {
    if (
      !configured() ||
      !company.matches("[a-z0-9-]{1,64}") ||
      !time.matches("[0-9]{10}") ||
      !signature.matches("[0-9a-f]{64}")
    ) return false;
    long difference = Instant.now().getEpochSecond() - Long.parseLong(time);
    return (
      Math.abs(difference) <= 300 &&
      MessageDigest.isEqual(
        sign("receipt", company, time, body),
        HexFormat.of().parseHex(signature)
      )
    );
  }

  enum Outcome {
    Retry,
    Reconcile,
    Awaiting,
  }

  Outcome send(String company, UUID id) {
    if (!configured()) return Outcome.Retry;
    String time = Long.toString(Instant.now().getEpochSecond());
    String body = "{\"id\":\"" + id + "\",\"type\":\"connection.test\"}";
    var request = HttpRequest.newBuilder(
      URI.create("http://127.0.0.1:" + port + "/peoplecore/probe")
    )
      .timeout(Duration.ofSeconds(4))
      .header("Content-Type", "application/json")
      .header("X-Company", company)
      .header("X-Time", time)
      .header("Idempotency-Key", id.toString())
      .header(
        "X-Signature",
        HexFormat.of().formatHex(sign("probe", company, time, body))
      )
      .POST(HttpRequest.BodyPublishers.ofString(body))
      .build();
    try {
      int status = client
        .send(request, HttpResponse.BodyHandlers.discarding())
        .statusCode();
      return status >= 200 && status < 300
        ? Outcome.Awaiting
        : Outcome.Reconcile;
    } catch (ConnectException | HttpConnectTimeoutException failure) {
      return Outcome.Retry;
    } catch (InterruptedException failure) {
      Thread.currentThread().interrupt();
      return Outcome.Reconcile;
    } catch (java.io.IOException failure) {
      return Outcome.Reconcile;
    }
  }
}
