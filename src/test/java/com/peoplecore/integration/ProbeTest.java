package com.peoplecore.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import javax.crypto.*;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;

@ActiveProfiles("test")
@SpringBootTest(
  properties = {
    "spring.datasource.url=${TEST_URL:jdbc:h2:mem:probe;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE}",
    "spring.datasource.username=${TEST_USER:sa}",
    "spring.datasource.password=${TEST_PASSWORD:}",
    "ADMIN_EMAIL=admin@example.test",
    "ADMIN_PASSWORD=test-password-123",
    "peoplecore.worker-delay=3600000",
  }
)
@AutoConfigureMockMvc
class ProbeTest {

  static HttpServer server;
  static final byte[] secret = new byte[32];
  static final String base = "/api/v1/integrations";

  @Autowired
  MockMvc mvc;

  @Autowired
  ProbeWorker worker;

  @Autowired
  JdbcTemplate db;

  @DynamicPropertySource
  static void config(DynamicPropertyRegistry props) throws Exception {
    new java.security.SecureRandom().nextBytes(secret);
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    int port = server.getAddress().getPort();
    props.add("PEOPLECORE_PROBE_PORT", () -> port);
    props.add("PEOPLECORE_PROBE_SECRET", () ->
      Base64.getEncoder().encodeToString(secret)
    );
  }

  @AfterAll
  static void stop() {
    if (server != null) server.stop(0);
  }

  static String signature(
    String kind,
    String time,
    String body
  ) throws Exception {
    var mac = Mac.getInstance("HmacSHA256");
    mac.init(new SecretKeySpec(secret, "HmacSHA256"));
    return HexFormat.of().formatHex(
      mac.doFinal(
        ("v1\n" + kind + "\nlocal\n" + time + "\n" + body).getBytes(
          StandardCharsets.UTF_8
        )
      )
    );
  }

  int queue(UUID id) throws Exception {
    return mvc
      .perform(
        post(base + "/probes")
          .with(user("admin@example.test").roles("ADMIN"))
          .with(csrf())
          .contentType("application/json")
          .content("{\"id\":\"" + id + "\"}")
      )
      .andReturn()
      .getResponse()
      .getStatus();
  }

  int receipt(UUID id, String time, String signature) throws Exception {
    return mvc
      .perform(
        post(base + "/receipt")
          .header("X-Company", "local")
          .header("X-Time", time)
          .header("X-Signature", signature)
          .header("X-Probe", id.toString())
      )
      .andReturn()
      .getResponse()
      .getStatus();
  }

  String state(UUID id) {
    return db.queryForObject(
      "select state from integration_probes where id=?",
      String.class,
      id
    );
  }

  @Test
  void signedTransport() throws Exception {
    var calls = new AtomicInteger();
    var correct = new AtomicBoolean();
    var response = new AtomicInteger(202);
    var id = UUID.randomUUID();
    server.createContext("/peoplecore/probe", exchange -> {
      try {
        var h = exchange.getRequestHeaders();
        var body = new String(
          exchange.getRequestBody().readAllBytes(),
          StandardCharsets.UTF_8
        );
        calls.incrementAndGet();
        correct.set(
          body.equals("{\"id\":\"" + id + "\",\"type\":\"connection.test\"}") &&
            h.getFirst("Idempotency-Key").equals(id.toString()) &&
            signature("probe", h.getFirst("X-Time"), body).equals(
              h.getFirst("X-Signature")
            )
        );
        exchange.sendResponseHeaders(response.get(), -1);
      } catch (Exception e) {
        throw new IllegalStateException(e);
      } finally {
        exchange.close();
      }
    });
    server.start();
    assertEquals(200, queue(id));
    assertEquals(200, queue(id));
    worker.tick();
    worker.tick();
    assertEquals(1, calls.get());
    assertTrue(correct.get());
    assertEquals("Awaiting", state(id));
    String before = Long.toString(
      Instant.now().minusSeconds(360).getEpochSecond()
    );
    assertEquals(
      401,
      receipt(id, before, signature("receipt", before, id.toString()))
    );
    String now = Long.toString(Instant.now().getEpochSecond()),
      sig = signature("receipt", now, id.toString());
    assertEquals(401, receipt(id, now, "0".repeat(64)));
    var gate = new CyclicBarrier(2);
    try (var pool = Executors.newFixedThreadPool(2)) {
      Callable<Integer> send = () -> {
        gate.await(10, TimeUnit.SECONDS);
        return receipt(id, now, sig);
      };
      var a = pool.submit(send);
      var b = pool.submit(send);
      assertEquals(200, a.get());
      assertEquals(200, b.get());
    }
    assertEquals("Delivered", state(id));
    assertEquals(
      1,
      db.queryForObject(
        "select count(*) from integration_receipts where probe_id=?",
        Integer.class,
        id
      )
    );
    response.set(503);
    var uncertain = UUID.randomUUID();
    assertEquals(200, queue(uncertain));
    worker.tick();
    worker.tick();
    assertEquals("Reconcile", state(uncertain));
    assertEquals(2, calls.get());
    mvc
      .perform(
        post(base + "/probes/" + uncertain + "/review")
          .with(user("admin@example.test").roles("ADMIN"))
          .with(csrf())
          .contentType("application/json")
          .content("{\"outcome\":\"NotReceived\"}")
      )
      .andExpect(status().isOk());
    server.stop(0);
    server = null;
    var offline = UUID.randomUUID();
    assertEquals(200, queue(offline));
    for (int n = 1; n <= 3; n++) {
      worker.tick();
      assertEquals(n == 3 ? "Failed" : "Retry", state(offline));
      db.update(
        "update integration_probes set next_at=current_timestamp where id=?",
        offline
      );
    }
  }
}
