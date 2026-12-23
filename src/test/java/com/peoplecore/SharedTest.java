package com.peoplecore;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

@EnabledIfSystemProperty(named = "shared.integration", matches = "true")
@SpringBootTest(
  webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
  properties = {
    "spring.datasource.hikari.maximum-pool-size=1",
    "peoplecore.alert-mail=true",
    "SMTP_FROM=sender@example.test",
    "peoplecore.worker-delay=3600000",
  }
)
@ActiveProfiles("shared")
@AutoConfigureMockMvc
class SharedTest {

  @Autowired
  MockMvc mvc;

  @Autowired
  JdbcTemplate db;

  @Autowired
  TransactionTemplate transaction;

  @Autowired
  ObjectMapper mapper;

  @MockitoBean
  org.springframework.mail.javamail.JavaMailSenderImpl mail;

  final AtomicReference<String> code = new AtomicReference<>();
  final String api = "/api/v1/";
  final String tag = UUID.randomUUID().toString().substring(0, 8);
  final String email = tag + "@example.test";
  final String password = UUID.randomUUID().toString();
  UUID a, b, foreign;
  JdbcTemplate owner;

  @BeforeEach
  void prepare() {
    owner = new JdbcTemplate(
      new DriverManagerDataSource(
        System.getenv("DATABASE_URL"),
        System.getenv("MIGRATION_USER"),
        System.getenv("MIGRATION_PASSWORD")
      )
    );
    a = company("a", "Alpha", email);
    b = company("b", "Bravo", email);
    foreign = company("z", "Zulu", "other" + email);
    doAnswer(call -> {
      SimpleMailMessage msg = call.getArgument(0);
      assertEquals("sender@example.test", msg.getFrom());
      code.set(msg.getText().split(" is ")[1].substring(0, 8));
      return null;
    })
      .when(mail)
      .send(any(SimpleMailMessage.class));
  }

  UUID company(String slug, String name, String user) {
    return owner.queryForObject(
      "select provision_company(?,?,?,?)",
      UUID.class,
      slug + tag,
      name,
      user,
      name + " owner"
    );
  }

  record Auth(String token, Cookie cookie) {}

  Auth postToken(
    String path,
    Map<String, ?> input,
    String auth,
    Cookie cookie
  ) throws Exception {
    var request = post(api + path)
      .with(csrf())
      .contentType("application/json")
      .content(mapper.writeValueAsBytes(input));
    if (auth != null) request.header("Authorization", "Bearer " + auth);
    if (cookie != null) request.cookie(cookie);
    var r = mvc
      .perform(request)
      .andExpect(status().isOk())
      .andReturn()
      .getResponse();
    assertTrue(r.getHeader("Set-Cookie").contains("HttpOnly"));
    assertTrue(r.getHeader("Set-Cookie").contains("Secure"));
    return new Auth(
      mapper.readTree(r.getContentAsString()).get("accessToken").asText(),
      r.getCookie("__Host-pc")
    );
  }

  Auth login(String purpose) throws Exception {
    var result = mvc
      .perform(
        post(api + "auth/login")
          .with(csrf())
          .contentType("application/json")
          .content(
            mapper.writeValueAsBytes(
              Map.of(
                "username",
                email,
                "purpose",
                purpose,
                "password",
                password
              )
            )
          )
      )
      .andExpect(status().isOk())
      .andReturn();
    String id = mapper
      .readTree(result.getResponse().getContentAsString())
      .get("challenge")
      .asText();
    assertNotNull(code.get());
    var body = Map.of(
      "challenge",
      id,
      "code",
      code.get(),
      "password",
      password
    );
    var grant = postToken("auth/verify", body, null, null);
    mvc
      .perform(
        post(api + "auth/verify")
          .with(csrf())
          .contentType("application/json")
          .content(mapper.writeValueAsBytes(body))
      )
      .andExpect(status().isUnauthorized());
    return grant;
  }

  void bind(UUID tenant) {
    db.queryForObject(
      "select set_config('peoplecore.tenant',?,true)",
      String.class,
      tenant.toString()
    );
  }

  @Test
  void restrictedColumnUpdates() {
    assertEquals(
      0,
      db.queryForObject(
        """
        select count(*) from pg_class
        where relnamespace='public'::regnamespace and relkind in ('r','p')
          and has_table_privilege(current_user,oid,'UPDATE')
        """,
        Integer.class
      )
    );
    assertEquals(
      0,
      db.queryForObject(
        """
        select count(*) from information_schema.columns
        where table_schema='public' and column_name='tenant_id'
          and has_column_privilege(current_user,format('public.%I',table_name),column_name,'UPDATE')
        """,
        Integer.class
      )
    );
    for (String sql : List.of(
      "update employees set access_role='ADMIN'",
      "update employees set password_hash='!'",
      "update employees set tenant_id=tenant_id",
      "update memberships set tenant_id=tenant_id where false",
      "update login_sessions set tenant_id=tenant_id where false",
      "update accounts set email=email where false"
    )) {
      var error = assertThrows(
        org.springframework.dao.DataAccessException.class,
        () ->
          transaction.executeWithoutResult(status -> {
            bind(a);
            db.update(sql);
            status.setRollbackOnly();
          })
      );
      var cause = assertInstanceOf(
        java.sql.SQLException.class,
        error.getMostSpecificCause()
      );
      assertEquals("42501", cause.getSQLState(), sql);
    }
    transaction.executeWithoutResult(status -> {
      bind(a);
      assertEquals(1, db.update("update employees set title='Coordinator'"));
      bind(b);
      assertEquals(
        0,
        db.queryForObject(
          "select count(*) from employees where title='Coordinator'",
          Integer.class
        )
      );
      status.setRollbackOnly();
    });
  }

  @Test
  void scopeAndRelationships() {
    assertEquals(
      "peoplecore_app",
      db.queryForObject("select current_user", String.class)
    );
    assertEquals(
      0,
      db.queryForObject("select count(*) from employees", Integer.class)
    );
    Long other = transaction.execute(status -> {
      bind(b);
      return db.queryForObject("select id from employees", Long.class);
    });
    assertThrows(
      org.springframework.dao.DataIntegrityViolationException.class,
      () ->
        transaction.executeWithoutResult(status -> {
          bind(a);
          db.update(
            "insert into attendance(employee,work_day,arrival) values(?,current_date,now())",
            other
          );
        })
    );
    assertThrows(org.springframework.dao.DataAccessException.class, () ->
      transaction.executeWithoutResult(status -> {
        bind(a);
        db.update("insert into departments(tenant_id,name) values(?,'Bad')", b);
      })
    );
    assertThrows(org.springframework.dao.DataAccessException.class, () ->
      db.update("delete from audit")
    );
    assertEquals(
      0,
      db.queryForObject("select count(*) from employees", Integer.class)
    );
  }

  @Test
  void tenants() throws Exception {
    var alpha = login("activate");
    String bearer = "Bearer " + alpha.token;
    mvc
      .perform(
        get(api + "workspace")
          .header("Authorization", bearer)
          .header("X-Tenant-ID", b)
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.employees.length()").value(1))
      .andExpect(jsonPath("$.me.name").value("Alpha owner"));
    mvc
      .perform(
        post(api + "sessions/switch")
          .with(csrf())
          .header("Authorization", bearer)
          .contentType("application/json")
          .content("{\"company\":\"" + foreign + "\"}")
      )
      .andExpect(status().isForbidden());
    Long other = transaction.execute(status -> {
      bind(b);
      return db.queryForObject("select id from employees", Long.class);
    });
    mvc
      .perform(
        post(api + "employees/" + other + "/deactivate")
          .with(csrf())
          .header("Authorization", bearer)
      )
      .andExpect(status().isConflict());
    mvc
      .perform(
        post(api + "jobs")
          .with(csrf())
          .header("Authorization", bearer)
          .contentType("application/json")
          .content(
            """
            {"title":"Engineer","department":"People","location":"Remote"}
            """
          )
      )
      .andExpect(status().isOk());
    mvc
      .perform(get(api + "careers?company=b" + tag))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.length()").value(0));
    var result = mvc
      .perform(get(api + "careers?company=a" + tag))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.length()").value(1))
      .andReturn();
    long job = mapper
      .readTree(result.getResponse().getContentAsString())
      .get(0)
      .get("id")
      .asLong();
    mvc
      .perform(
        post(api + "careers?company=b" + tag)
          .with(csrf())
          .contentType("application/json")
          .content(
            "{\"job\":" +
              job +
              ",\"name\":\"Test\",\"email\":\"test@example.test\"}"
          )
      )
      .andExpect(status().isConflict());
    var bravo = postToken(
      "sessions/switch",
      Map.of("company", b),
      alpha.token,
      null
    );
    mvc
      .perform(get(api + "workspace").header("Authorization", bearer))
      .andExpect(status().isUnauthorized());
    mvc
      .perform(
        get(api + "workspace").header("Authorization", "Bearer " + bravo.token)
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.me.name").value("Bravo owner"));
    owner.update("update companies set active=false where id=?", b);
    mvc
      .perform(
        get(api + "workspace").header("Authorization", "Bearer " + bravo.token)
      )
      .andExpect(status().isUnauthorized());
  }

  @Test
  void replay() throws Exception {
    var first = login("activate");
    var second = postToken("auth/refresh", Map.of(), null, first.cookie);
    mvc
      .perform(
        post(api + "auth/refresh")
          .with(csrf())
          .cookie(first.cookie)
      )
      .andExpect(status().isUnauthorized());
    mvc
      .perform(
        get(api + "workspace").header("Authorization", "Bearer " + second.token)
      )
      .andExpect(status().isUnauthorized());
    var third = login("login");
    mvc
      .perform(
        post(api + "auth/logout-all")
          .with(csrf())
          .header("Authorization", "Bearer " + third.token)
      )
      .andExpect(status().isOk());
    mvc
      .perform(
        get(api + "workspace").header("Authorization", "Bearer " + third.token)
      )
      .andExpect(status().isUnauthorized());
  }

  @org.springframework.boot.test.web.server.LocalServerPort
  int port;

  void employeeRole() {
    // Only a privileged fixture may assign roles. Scope it even when the
    // test database owner bypasses row-level security.
    var manager =
      new org.springframework.jdbc.datasource.DataSourceTransactionManager(
        Objects.requireNonNull(owner.getDataSource())
      );
    new TransactionTemplate(manager).executeWithoutResult(status -> {
      owner.queryForObject(
        "select set_config('peoplecore.tenant',?,true)",
        String.class,
        b.toString()
      );
      assertEquals(
        1,
        owner.update(
          "update employees set access_role='EMPLOYEE' where tenant_id=?",
          b
        )
      );
    });
  }

  @Test
  void reducedPermissions() throws Exception {
    employeeRole();
    var alpha = login("activate");
    var bravo = postToken(
      "sessions/switch",
      Map.of("company", b),
      alpha.token,
      null
    );
    String bearer = "Bearer " + bravo.token;
    mvc
      .perform(get(api + "employees").header("Authorization", bearer))
      .andExpect(status().isForbidden());
    mvc
      .perform(get(api + "workspace").header("Authorization", bearer))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.audit").doesNotExist())
      .andExpect(jsonPath("$.me.access_role").value("EMPLOYEE"));
    mvc
      .perform(
        post(api + "payroll/generate")
          .with(csrf())
          .header("Authorization", bearer)
          .contentType("application/json")
          .content("{}")
      )
      .andExpect(status().isForbidden());
    mvc
      .perform(
        post(api + "attendance/check-in").header("Authorization", bearer)
      )
      .andExpect(status().isForbidden());
    mvc
      .perform(
        post(api + "attendance/check-in")
          .with(csrf())
          .header("Authorization", bearer)
      )
      .andExpect(status().isOk());
    owner.update("update memberships set active=false where tenant_id=?", b);
    mvc
      .perform(get(api + "workspace").header("Authorization", bearer))
      .andExpect(status().isUnauthorized());
  }

  @Test
  void accountRecovery() throws Exception {
    var first = login("activate");
    var replacement = login("reset");
    mvc
      .perform(
        get(api + "workspace").header("Authorization", "Bearer " + first.token)
      )
      .andExpect(status().isUnauthorized());
    mvc
      .perform(
        get(api + "workspace").header(
          "Authorization",
          "Bearer " + replacement.token
        )
      )
      .andExpect(status().isOk());
    for (int i = 0; i < 5; i++) mvc
      .perform(
        post(api + "auth/login")
          .with(csrf())
          .contentType("application/json")
          .content(
            mapper.writeValueAsBytes(
              Map.of(
                "username",
                email,
                "purpose",
                "login",
                "password",
                "incorrect"
              )
            )
          )
      )
      .andExpect(status().isOk());
    assertTrue(
      db.queryForObject(
        "select locked_until>now() from accounts where email=?",
        Boolean.class,
        email
      )
    );
  }

  @Test
  @EnabledIfSystemProperty(named = "shared.browser", matches = "true")
  void browser() throws Exception {
    employeeRole();
    var child = new ProcessBuilder(
      "node",
      "web/shared-check.mjs",
      "http://127.0.0.1:" + port + "/",
      email
    )
      .redirectError(ProcessBuilder.Redirect.INHERIT)
      .start();
    try {
      for (
        int i = 0;
        i < 250 && code.get() == null && child.isAlive();
        i++
      ) Thread.sleep(100);
      assertNotNull(code.get(), "Browser did not request an activation code");
      try (var writer = child.outputWriter()) {
        writer.write(code.get() + "\n");
      }
      assertTrue(child.waitFor(60, java.util.concurrent.TimeUnit.SECONDS));
      assertEquals(0, child.exitValue());
    } finally {
      child.destroy();
    }
  }

  @Test
  void authenticatorEnrollment() throws Exception {
    var auth = login("activate");
    String bearer = "Bearer " + auth.token;
    var setup = mvc
      .perform(
        post(api + "auth/authenticator")
          .header("Authorization", bearer)
          .with(csrf())
          .contentType("application/json")
          .content(mapper.writeValueAsBytes(Map.of("password", password)))
      )
      .andExpect(status().isOk())
      .andReturn();
    String secret = mapper
      .readTree(setup.getResponse().getContentAsString())
      .get("secret")
      .asText();
    long step = java.time.Instant.now().getEpochSecond() / 30;
    var generator = new dev.samstevens.totp.code.DefaultCodeGenerator();
    var otp = generator.generate(secret, step - 1);
    mvc
      .perform(
        post(api + "auth/confirm")
          .header("Authorization", bearer)
          .with(csrf())
          .contentType("application/json")
          .content(mapper.writeValueAsBytes(Map.of("otp", otp)))
      )
      .andExpect(status().isOk());
    assertNotEquals(
      secret,
      db.queryForObject(
        "select authenticator from accounts where email=?",
        String.class,
        email
      )
    );
    var result = mvc
      .perform(
        post(api + "auth/login")
          .with(csrf())
          .contentType("application/json")
          .content(
            mapper.writeValueAsBytes(
              Map.of(
                "username",
                email,
                "purpose",
                "login",
                "password",
                password
              )
            )
          )
      )
      .andExpect(status().isOk())
      .andReturn();
    String id = mapper
      .readTree(result.getResponse().getContentAsString())
      .get("challenge")
      .asText();
    var body = new HashMap<>(
      Map.of("challenge", id, "code", code.get(), "otp", otp)
    );
    mvc
      .perform(
        post(api + "auth/verify")
          .with(csrf())
          .contentType("application/json")
          .content(mapper.writeValueAsBytes(body))
      )
      .andExpect(status().isUnauthorized());
    body.put(
      "otp",
      generator.generate(secret, java.time.Instant.now().getEpochSecond() / 30)
    );
    postToken("auth/verify", body, null, null);
  }

  @Test
  void newMemberAndDeactivation() throws Exception {
    String bearer = "Bearer " + login("activate").token;
    String employee = "new" + email;
    mvc
      .perform(
        post(api + "employees")
          .with(csrf())
          .header("Authorization", bearer)
          .contentType("application/json")
          .content(
            """
             {"name":"Member","email":"%s","department":"People","title":"Assistant","joined":"2026-01-01","access_role":"EMPLOYEE"}
            """.formatted(employee)
          )
      )
      .andExpect(status().isOk());
    var id = db.queryForObject(
      "select employee from memberships join accounts on account_id=accounts.id where email=?",
      Long.class,
      employee
    );
    mvc
      .perform(
        post(api + "employees/" + id + "/deactivate")
          .with(csrf())
          .header("Authorization", bearer)
      )
      .andExpect(status().isOk());
    assertFalse(
      db.queryForObject(
        "select active from memberships where employee=?",
        Boolean.class,
        id
      )
    );
  }

  @Test
  void workforceIsolation() throws Exception {
    String bearer = "Bearer " + login("activate").token;
    Long other = transaction.execute(status -> {
      bind(b);
      return db.queryForObject("select id from employees", Long.class);
    });
    Long own = transaction.execute(status -> {
      bind(a);
      return db.queryForObject("select id from employees", Long.class);
    });
    mvc
      .perform(get(api + "profiles/" + other).header("Authorization", bearer))
      .andExpect(status().isNotFound());
    mvc
      .perform(
        post(api + "profiles/" + own + "/assignment")
          .header("Authorization", bearer)
          .with(csrf())
          .contentType("application/json")
          .content(
            new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsBytes(
              java.util.Map.of(
                "manager_id",
                other,
                "employment_type",
                "Permanent",
                "revision",
                0
              )
            )
          )
      )
      .andExpect(status().isConflict());
    mvc
      .perform(
        post(api + "organization/items")
          .header("Authorization", bearer)
          .with(csrf())
          .contentType("application/json")
          .content(
            """
              {"kind":"Office","name":"Private site","details":"Tower 1"}
            """
          )
      )
      .andExpect(status().isOk());
    mvc
      .perform(
        post(api + "employees/import")
          .header("Authorization", bearer)
          .with(csrf())
          .contentType("application/json")
          .content(
            mapper.writeValueAsBytes(
              Map.of(
                "csv",
                "name,email,department,title,joined\nImport," +
                  tag +
                  "-import@example.test,People,Sales,2026-01-01"
              )
            )
          )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.created").value(1));
    transaction.executeWithoutResult(status -> {
      bind(b);
      assertEquals(
        0,
        db.queryForObject("select count(*) from org_items", Integer.class)
      );
      assertEquals(
        0,
        db.queryForObject(
          "select count(*) from employment_history",
          Integer.class
        )
      );
      assertEquals(
        1,
        db.queryForObject("select count(*) from employees", Integer.class)
      );
    });
  }

  @Autowired
  com.peoplecore.workflow.DeliveryWorker worker;

  @Test
  void companyOutbox() throws Exception {
    var token = "Bearer " + login("activate").token;
    mvc
      .perform(
        post(api + "notifications/preferences")
          .with(csrf())
          .header("Authorization", token)
          .contentType("application/json")
          .content("{\"email\":true}")
      )
      .andExpect(status().isOk());
    String announcement = mapper.writeValueAsString(
      Map.of("id", UUID.randomUUID(), "message", "Internal announcement")
    );
    for (int i = 0; i < 2; i++) mvc
      .perform(
        post(api + "notifications/announce")
          .with(csrf())
          .header("Authorization", token)
          .contentType("application/json")
          .content(announcement)
      )
      .andExpect(status().isOk());
    mvc
      .perform(get(api + "notifications").header("Authorization", token))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.unread").value(1));
    var notice = transaction.execute(status -> {
      bind(a);
      return db.queryForObject("select id from notices", UUID.class);
    });
    transaction.executeWithoutResult(status -> {
      bind(b);
      assertEquals(
        0,
        db.queryForObject(
          "select count(*) from notices where id=?",
          Integer.class,
          notice
        )
      );
    });
    doThrow(
      new org.springframework.mail.MailAuthenticationException("unavailable")
    )
      .doAnswer(call -> {
        SimpleMailMessage message = call.getArgument(0);
        assertEquals("sender@example.test", message.getFrom());
        return null;
      })
      .when(mail)
      .send(any(SimpleMailMessage.class));
    worker.tick();
    transaction.executeWithoutResult(status -> {
      bind(a);
      assertEquals(
        "Queued",
        db.queryForObject(
          "select delivery from notices where id=?",
          String.class,
          notice
        )
      );
      db.update(
        "update notices set next_attempt=current_timestamp where id=?",
        notice
      );
    });
    worker.tick();
    worker.tick();
    transaction.executeWithoutResult(status -> {
      bind(a);
      assertEquals(
        "Sent",
        db.queryForObject(
          "select delivery from notices where id=?",
          String.class,
          notice
        )
      );
      assertEquals(
        2,
        db.queryForObject(
          "select count(*) from notice_attempts where notice_id=?",
          Integer.class,
          notice
        )
      );
    });
    doThrow(new org.springframework.mail.MailSendException("unknown"))
      .when(mail)
      .send(any(SimpleMailMessage.class));
    mvc
      .perform(
        post(api + "notifications/announce")
          .with(csrf())
          .header("Authorization", token)
          .contentType("application/json")
          .content(
            mapper.writeValueAsString(
              Map.of("id", UUID.randomUUID(), "message", "Timeout")
            )
          )
      )
      .andExpect(status().isOk());
    worker.tick();
    worker.tick();
    transaction.executeWithoutResult(status -> {
      bind(a);
      assertEquals(
        1,
        db.queryForObject(
          "select count(*) from notices where delivery='Review' and attempts=1",
          Integer.class
        )
      );
    });
  }

  @Test
  void flowIsolation() throws Exception {
    var first = login("activate");
    String bearer = "Bearer " + first.token;
    mvc
      .perform(
        post(api + "employees")
          .with(csrf())
          .header("Authorization", bearer)
          .contentType("application/json")
          .content(
            mapper.writeValueAsBytes(
              Map.of(
                "name",
                "Case Reviewer",
                "title",
                "Advisor",
                "department",
                "People",
                "joined",
                "2026-01-01",
                "access_role",
                "HR",
                "email",
                "review" + email
              )
            )
          )
      )
      .andExpect(status().isOk());
    mvc
      .perform(
        post(api + "approvals/rules")
          .with(csrf())
          .header("Authorization", bearer)
          .contentType("application/json")
          .content(
            mapper.writeValueAsBytes(
              Map.of("label", "Access", "route", "HR", "hours", 2)
            )
          )
      )
      .andExpect(status().isOk());
    UUID rule = transaction.execute(status -> {
      bind(a);
      return db.queryForObject("select id from flow_rules", UUID.class);
    });
    UUID request = UUID.randomUUID();
    var body = mapper.writeValueAsBytes(
      Map.of(
        "id",
        request,
        "rule",
        rule,
        "subject",
        "Private request",
        "amount",
        5
      )
    );
    mvc
      .perform(
        post(api + "approvals")
          .with(csrf())
          .header("Authorization", bearer)
          .contentType("application/json")
          .content(body)
      )
      .andExpect(status().isOk());
    mvc
      .perform(get(api + "approvals").header("Authorization", bearer))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.requests[0].subject").value("Private request"));
    var other = postToken(
      "sessions/switch",
      Map.of("company", b),
      first.token,
      null
    );
    String second = "Bearer " + other.token;
    mvc
      .perform(get(api + "approvals").header("Authorization", second))
      .andExpect(jsonPath("$.requests.length()").value(0))
      .andExpect(jsonPath("$.rules.length()").value(0));
    mvc
      .perform(
        get(api + "approvals/" + request + "/history").header(
          "Authorization",
          second
        )
      )
      .andExpect(status().isConflict());
    mvc
      .perform(
        post(api + "approvals/" + request + "/cancel")
          .with(csrf())
          .header("Authorization", second)
      )
      .andExpect(status().isConflict());
    transaction.executeWithoutResult(status -> {
      bind(b);
      for (String table : List.of("flow_events", "flow_tasks", "notices"))
        assertEquals(
          0,
          db.queryForObject("select count(*) from " + table, Integer.class)
        );
    });
  }

  @Test
  void applicantIsolation() throws Exception {
    var token = "Bearer " + login("activate").token;
    mvc
      .perform(
        post(api + "jobs")
          .with(csrf())
          .header("Authorization", token)
          .contentType("application/json")
          .content(
            mapper.writeValueAsBytes(
              Map.of(
                "title",
                "Advisor",
                "department",
                "People",
                "location",
                "Remote"
              )
            )
          )
      )
      .andExpect(status().isOk());
    long job = transaction.execute(s -> {
      bind(a);
      return db.queryForObject("select id from jobs", Long.class);
    });
    var apply = mvc
      .perform(
        post(api + "careers?company=a" + tag)
          .with(csrf())
          .contentType("application/json")
          .content(
            mapper.writeValueAsBytes(
              Map.of(
                "job",
                job,
                "name",
                "Person",
                "email",
                "person@example.test"
              )
            )
          )
      )
      .andExpect(status().isOk())
      .andReturn();
    String code = mapper
      .readTree(apply.getResponse().getContentAsByteArray())
      .get("code")
      .asText();
    var payload = mapper.writeValueAsBytes(
      Map.of("code", code, "action", "view")
    );
    mvc
      .perform(
        post(api + "careers/portal?company=b" + tag)
          .with(csrf())
          .contentType("application/json")
          .content(payload)
      )
      .andExpect(status().isForbidden());
    mvc
      .perform(
        post(api + "careers/portal?company=a" + tag)
          .with(csrf())
          .contentType("application/json")
          .content(payload)
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.title").value("Advisor"));
    long application = transaction.execute(s -> {
      bind(a);
      return db.queryForObject("select id from applications", Long.class);
    });
    mvc
      .perform(
        post(api + "applications/tests")
          .header("Authorization", token)
          .with(csrf())
          .contentType("application/json")
          .content(
            mapper.writeValueAsBytes(
              Map.of(
                "title",
                "Writing",
                "minutes",
                5,
                "pass_percent",
                50,
                "questions",
                List.of(
                  Map.of(
                    "kind",
                    "Written",
                    "section",
                    "Writing",
                    "prompt",
                    "Explain",
                    "options",
                    List.of()
                  )
                )
              )
            )
          )
      )
      .andExpect(status().isOk());
    var invite = transaction.execute(s -> {
      bind(a);
      return Map.of(
        "assessment",
        db.queryForObject("select id from assessment_bank", UUID.class),
        "evaluator",
        db.queryForObject("select id from employees", Long.class),
        "days",
        1
      );
    });
    mvc
      .perform(
        post(api + "applications/" + application + "/invite")
          .header("Authorization", token)
          .with(csrf())
          .contentType("application/json")
          .content(mapper.writeValueAsBytes(invite))
      )
      .andExpect(status().isOk());
    UUID test = transaction.execute(s -> {
      bind(a);
      return db.queryForObject("select id from test_attempts", UUID.class);
    });
    mvc
      .perform(
        post(api + "careers/portal?company=a" + tag)
          .with(csrf())
          .contentType("application/json")
          .content(
            mapper.writeValueAsBytes(
              Map.of("code", code, "action", "start", "test", test)
            )
          )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.tests[0].items[0].prompt").value("Explain"));
    mvc
      .perform(
        post(api + "careers/portal?company=a" + tag)
          .with(csrf())
          .contentType("application/json")
          .content(
            mapper.writeValueAsBytes(
              Map.of(
                "code",
                code,
                "action",
                "submit",
                "test",
                test,
                "answers",
                List.of("Response")
              )
            )
          )
      )
      .andExpect(status().isOk());
    mvc
      .perform(
        post(api + "applications/" + application + "/grade")
          .header("Authorization", token)
          .with(csrf())
          .contentType("application/json")
          .content(
            mapper.writeValueAsBytes(
              Map.of("test", test, "points", 75, "review", "Reviewed")
            )
          )
      )
      .andExpect(status().isOk());
    transaction.executeWithoutResult(s -> {
      bind(b);
      for (String table : List.of(
        "assessment_bank",
        "test_attempts",
        "hiring_events"
      ))
        assertEquals(
          0,
          db.queryForObject("select count(*) from " + table, Integer.class)
        );
    });
  }

  @MockitoBean
  com.peoplecore.documents.FileInspection scanner;

  private String joiningPost(
    String token,
    String path,
    Object payload,
    int statusCode
  ) throws Exception {
    return mvc
      .perform(
        post(api + path)
          .with(csrf())
          .header("Authorization", token)
          .contentType("application/json")
          .content(mapper.writeValueAsBytes(payload))
      )
      .andExpect(status().is(statusCode))
      .andReturn()
      .getResponse()
      .getContentAsString();
  }

  @Test
  void onboardingIsolation() throws Exception {
    var auth = login("activate");
    String token = "Bearer " + auth.token;
    String person = "starter" + email;
    long me = transaction.execute(s -> {
      bind(a);
      db.update(
        "insert into jobs(title,department,location) values('Tester','People','Remote')"
      );
      return db.queryForObject("select id from employees", Long.class);
    });
    long job = transaction.execute(s -> {
      bind(a);
      return db.queryForObject("select id from jobs", Long.class);
    });
    String code = mapper
      .readTree(
        mvc
          .perform(
            post(api + "careers?company=a" + tag)
              .with(csrf())
              .contentType("application/json")
              .content(
                mapper.writeValueAsBytes(
                  Map.of("job", job, "name", "Starter", "email", person)
                )
              )
          )
          .andExpect(status().isOk())
          .andReturn()
          .getResponse()
          .getContentAsByteArray()
      )
      .get("code")
      .asText();
    long applicant = transaction.execute(s -> {
      bind(a);
      db.update("update applications set stage='Onboarding'");
      return db.queryForObject("select id from applications", Long.class);
    });
    var template = mapper.readValue(
      joiningPost(
        token,
        "onboarding/templates",
        Map.of(
          "title",
          "Team",
          "department",
          "People",
          "agreement",
          "Terms",
          "policy",
          "Handbook",
          "hr_task",
          "Meet",
          "it_task",
          "Prepare",
          "evidence",
          "Certificate"
        ),
        200
      ),
      UUID.class
    );
    var plan = mapper.readValue(
      joiningPost(
        token,
        "onboarding/plans",
        Map.of(
          "applicant",
          applicant,
          "template",
          template,
          "buddy",
          me,
          "hr",
          me,
          "it",
          me,
          "equipment",
          "Laptop",
          "induction",
          java.time.LocalDateTime.now().plusDays(1).toString(),
          "probation",
          java.time.LocalDate.now().plusDays(10).toString()
        ),
        200
      ),
      UUID.class
    );
    mvc
      .perform(get(api + "onboarding").header("Authorization", token))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.plans.length()").value(1));
    var hire = Map.of(
      "name",
      "Starter",
      "email",
      person,
      "joined",
      java.time.LocalDate.now().toString(),
      "department",
      "People",
      "title",
      "Tester",
      "application",
      applicant,
      "access_role",
      "EMPLOYEE"
    );
    joiningPost(token, "onboarding/plans/" + plan + "/witness", Map.of(), 409);
    mvc
      .perform(
        post(api + "careers/portal?company=a" + tag)
          .with(csrf())
          .contentType("application/json")
          .content(
            mapper.writeValueAsBytes(
              Map.of("code", code, "action", "acknowledge", "plan", plan)
            )
          )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.joining.acknowledged").exists());
    for (UUID task : transaction.execute(s -> {
      bind(a);
      return db.queryForList("select id from joining_tasks", UUID.class);
    }))
      joiningPost(token, "onboarding/tasks/" + task, Map.of(), 200);
    when(scanner.scan(any(byte[].class))).thenReturn("Quarantined", "Review");
    var part = new org.springframework.mock.web.MockMultipartFile(
      "file",
      "proof.txt",
      "text/plain",
      "Evidence".getBytes()
    );
    var id = mapper.readValue(
      mvc
        .perform(
          multipart(api + "careers/documents?company=a" + tag)
            .file(part)
            .header("X-Application-Code", code)
            .with(csrf())
        )
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsByteArray(),
      UUID.class
    );
    String path = "documents/" + id + "/";
    joiningPost(token, path + "download", Map.of(), 409);
    joiningPost(token, "employees", hire, 409);
    joiningPost(token, path + "rescan", Map.of(), 200);
    joiningPost(token, path + "approve", Map.of(), 200);
    try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
      var start = new java.util.concurrent.CyclicBarrier(2);
      java.util.concurrent.Callable<String> convert = () -> {
        start.await(10, java.util.concurrent.TimeUnit.SECONDS);
        return joiningPost(token, "employees", hire, 200);
      };
      var one = pool.submit(convert);
      var two = pool.submit(convert);
      one.get();
      two.get();
    }
    transaction.executeWithoutResult(s -> {
      bind(a);
      assertEquals(
        1,
        db.queryForObject(
          "select count(*) from accounts ac join memberships m on ac.id=m.account_id join employees e on e.id=m.employee and e.tenant_id=m.tenant_id join applications ap on ap.employee_id=e.id where ac.email=?",
          Integer.class,
          person
        )
      );
      assertEquals(
        1,
        db.queryForObject(
          "select count(*) from private_documents where category='Agreement receipt'",
          Integer.class
        )
      );
    });
    mvc
      .perform(
        post(api + "careers/portal?company=a" + tag)
          .with(csrf())
          .contentType("application/json")
          .content(
            mapper.writeValueAsBytes(Map.of("code", code, "action", "view"))
          )
      )
      .andExpect(status().isForbidden());
    String other =
      "Bearer " +
      postToken(
        "sessions/switch",
        Map.of("company", b),
        auth.token,
        null
      ).token;
    joiningPost(other, path + "download", Map.of(), 409);
    transaction.executeWithoutResult(s -> {
      bind(b);
      for (String table : List.of(
        "private_documents",
        "document_events",
        "joining_plans",
        "joining_tasks",
        "joining_templates"
      ))
        assertEquals(
          0,
          db.queryForObject("select count(*) from " + table, Integer.class)
        );
    });
  }

  @Test
  void timeIsolation() throws Exception {
    String bearer = "Bearer " + login("activate").token;
    mvc
      .perform(
        post(api + "attendance/check-in")
          .with(csrf())
          .header("Authorization", bearer)
      )
      .andExpect(status().isOk());
    mvc
      .perform(get(api + "attendance").header("Authorization", bearer))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.current.length()").value(1));
    transaction.executeWithoutResult(status -> {
      bind(b);
      assertEquals(
        0,
        db.queryForObject("select count(*) from clock_sessions", Integer.class)
      );
    });
    mvc
      .perform(
        post(api + "attendance/check-out")
          .with(csrf())
          .header("Authorization", bearer)
      )
      .andExpect(status().isOk());
  }

  @Test
  void leaveIsolation() throws Exception {
    String bearer = "Bearer " + login("activate").token;
    var day = java.time.LocalDate.now().with(
      java.time.temporal.TemporalAdjusters.nextOrSame(
        java.time.DayOfWeek.MONDAY
      )
    );
    mvc
      .perform(
        post(api + "leaves")
          .header("Authorization", bearer)
          .with(csrf())
          .contentType("application/json")
          .content(
            mapper.writeValueAsBytes(
              Map.of(
                "kind",
                "Sick",
                "reason",
                "Test",
                "starts",
                day.toString(),
                "ends",
                day.toString()
              )
            )
          )
      )
      .andExpect(status().isOk());
    mvc
      .perform(get(api + "leaves").header("Authorization", bearer))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.ledger[0].delta_minutes").value(-480));
    long id = transaction.execute(status -> {
      bind(a);
      return db.queryForObject("select id from leaves", Long.class);
    });
    transaction.executeWithoutResult(status -> {
      bind(b);
      assertEquals(
        0,
        db.queryForObject("select count(*) from leave_ledger", Integer.class)
      );
    });
    var second = postToken(
      "sessions/switch",
      Map.of("company", b),
      bearer.substring(7),
      null
    );
    mvc
      .perform(
        patch(api + "leaves/" + id + "/cancel")
          .header("Authorization", "Bearer " + second.token)
          .with(csrf())
      )
      .andExpect(status().isConflict());
  }

  @Test
  void payrollIsolation() throws Exception {
    var first = login("activate");
    String bearer = "Bearer " + first.token;
    Long emp = transaction.execute(status -> {
      bind(a);
      return db.queryForObject("select id from employees", Long.class);
    });
    var terms = Map.of(
      "employee",
      emp,
      "effective",
      "2027-01",
      "components",
      Map.of(
        "basic",
        300,
        "housing",
        0,
        "allowances",
        0,
        "employeeContribution",
        0,
        "employerContribution",
        0,
        "overtimeRate",
        0
      )
    );
    mvc
      .perform(
        post(api + "payroll/structures")
          .with(csrf())
          .header("Authorization", bearer)
          .contentType("application/json")
          .content(mapper.writeValueAsBytes(terms))
      )
      .andExpect(status().isOk());
    mvc
      .perform(get(api + "payroll/office").header("Authorization", bearer))
      .andExpect(jsonPath("$.terms.length()").value(1));
    var other = postToken(
      "sessions/switch",
      Map.of("company", b),
      first.token,
      null
    );
    mvc
      .perform(
        get(api + "payroll/office").header(
          "Authorization",
          "Bearer " + other.token
        )
      )
      .andExpect(jsonPath("$.terms.length()").value(0));
    mvc
      .perform(
        post(api + "payroll/structures")
          .with(csrf())
          .header("Authorization", "Bearer " + other.token)
          .contentType("application/json")
          .content(mapper.writeValueAsBytes(terms))
      )
      .andExpect(status().isConflict());
    transaction.executeWithoutResult(status -> {
      bind(a);
      assertThrows(org.springframework.dao.DataAccessException.class, () ->
        db.update("update pay_terms set revision=3")
      );
      status.setRollbackOnly();
    });
  }

  @Test
  void developmentIsolation() throws Exception {
    var first = login("activate");
    String bearer = "Bearer " + first.token;
    Long emp = transaction.execute(status -> {
      bind(a);
      return db.queryForObject("select id from employees", Long.class);
    });
    String today = java.time.LocalDate.now().toString();
    var cycle = Map.of(
      "title",
      "Quarterly",
      "starts",
      today,
      "ends",
      today,
      "cadence",
      "Quarterly",
      "scale",
      5
    );
    var course = Map.of(
      "title",
      "Welcome",
      "category",
      "Induction",
      "skill",
      "Writing",
      "lesson",
      "Read this",
      "question",
      "Ready?",
      "solution",
      "Yes"
    );
    for (var path : List.of("performance/cycles", "learning/courses"))
      mvc
        .perform(
          post(api + path)
            .with(csrf())
            .header("Authorization", bearer)
            .contentType("application/json")
            .content(
              mapper.writeValueAsBytes(
                path.startsWith("performance") ? cycle : course
              )
            )
        )
        .andExpect(status().isOk());
    var id = transaction.execute(status -> {
      bind(a);
      return db.queryForObject("select id from courses", UUID.class);
    });
    mvc
      .perform(
        post(api + "learning/courses/" + id + "/assign")
          .with(csrf())
          .header("Authorization", bearer)
          .contentType("application/json")
          .content(
            mapper.writeValueAsBytes(
              Map.of("learners", List.of(emp), "expense", 0, "due", today)
            )
          )
      )
      .andExpect(status().isOk());
    var key = transaction.execute(status -> {
      bind(a);
      return db.queryForObject("select id from enrollments", UUID.class);
    });
    for (String action : List.of("start", "complete"))
      mvc
        .perform(
          post(api + "learning/" + key + "/" + action)
            .with(csrf())
            .header("Authorization", bearer)
            .contentType("application/json")
            .content("{\"answer\":\"Yes\"}")
        )
        .andExpect(status().isOk());
    var other = postToken(
      "sessions/switch",
      Map.of("company", b),
      first.token,
      null
    );
    bearer = "Bearer " + other.token;
    mvc
      .perform(get(api + "performance").header("Authorization", bearer))
      .andExpect(jsonPath("$.cycles.length()").value(0));
    mvc
      .perform(get(api + "learning").header("Authorization", bearer))
      .andExpect(jsonPath("$.courses.length()").value(0))
      .andExpect(jsonPath("$.enrollments.length()").value(0));
    mvc
      .perform(
        post(api + "learning/" + key + "/complete")
          .with(csrf())
          .header("Authorization", bearer)
          .contentType("application/json")
          .content("{\"answer\":\"Yes\"}")
      )
      .andExpect(status().isConflict());
  }

  @Test
  void operationsIsolation() throws Exception {
    var first = login("activate");
    var fixtures = Map.of(
      "assets/register",
      Map.of(
        "tag",
        "A-10",
        "name",
        "Notebook",
        "category",
        "Laptop",
        "condition",
        "New"
      ),
      "projects/clients",
      Map.of("name", "Client"),
      "expenses/categories",
      Map.of("name", "Rail", "limitAmount", 100)
    );
    for (var pair : fixtures.entrySet())
      mvc
        .perform(
          post(api + pair.getKey())
            .with(csrf())
            .header("Authorization", "Bearer " + first.token)
            .contentType("application/json")
            .content(mapper.writeValueAsBytes(pair.getValue()))
        )
        .andExpect(status().isOk());
    var asset = transaction.execute(s -> {
      bind(a);
      return db.queryForObject("select id from assets", UUID.class);
    });
    var other = postToken(
      "sessions/switch",
      Map.of("company", b),
      first.token,
      null
    );
    String bearer = "Bearer " + other.token;
    for (var pair : Map.of(
      "assets",
      "items",
      "projects",
      "clients",
      "expenses",
      "categories"
    ).entrySet())
      mvc
        .perform(get(api + pair.getKey()).header("Authorization", bearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$." + pair.getValue() + ".length()").value(0));
    mvc
      .perform(
        post(api + "assets/" + asset)
          .with(csrf())
          .header("Authorization", bearer)
          .contentType("application/json")
          .content(
            "{\"action\":\"Maintain\",\"revision\":1,\"condition\":\"Check\"}"
          )
      )
      .andExpect(status().isForbidden());
    for (var pair : fixtures.entrySet())
      mvc
        .perform(
          post(api + pair.getKey())
            .with(csrf())
            .header("Authorization", bearer)
            .contentType("application/json")
            .content(mapper.writeValueAsBytes(pair.getValue()))
        )
        .andExpect(status().isOk());
  }

  @Test
  void portalIsolation() throws Exception {
    var first = login("activate");
    UUID poll = UUID.randomUUID(),
      ticket = UUID.randomUUID();
    long officer = transaction.execute(s -> {
      bind(a);
      db.update(
        "insert into employees(name,email,department,title,joined,access_role,password_hash) values('Support','support@example.test','People','Staff',current_date,'HR','!')"
      );
      return db.queryForObject(
        "select id from employees where access_role='HR'",
        Long.class
      );
    });
    var fixtures = Map.of(
      "community/polls",
      Map.of("id", poll, "kind", "Poll", "question", "Restricted question"),
      "helpdesk",
      Map.of(
        "id",
        ticket,
        "officer",
        officer,
        "category",
        "Grievance",
        "priority",
        "Urgent",
        "subject",
        "Private",
        "message",
        "Restricted case"
      )
    );
    for (var pair : fixtures.entrySet())
      mvc
        .perform(
          post(api + pair.getKey())
            .with(csrf())
            .header("Authorization", "Bearer " + first.token)
            .contentType("application/json")
            .content(mapper.writeValueAsBytes(pair.getValue()))
        )
        .andExpect(status().isOk());
    var other = postToken(
      "sessions/switch",
      Map.of("company", b),
      first.token,
      null
    );
    String bearer = "Bearer " + other.token;
    for (var pair : Map.of(
      "community",
      "polls",
      "helpdesk",
      "cases"
    ).entrySet())
      mvc
        .perform(get(api + pair.getKey()).header("Authorization", bearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$." + pair.getValue() + ".length()").value(0));
    mvc
      .perform(get(api + "self-service").header("Authorization", bearer))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.directory.length()").value(1));
    mvc
      .perform(
        post(api + "helpdesk/" + ticket)
          .with(csrf())
          .header("Authorization", bearer)
          .contentType("application/json")
          .content(
            mapper.writeValueAsBytes(
              Map.of(
                "id",
                UUID.randomUUID(),
                "action",
                "Reply",
                "revision",
                1,
                "message",
                "Forbidden"
              )
            )
          )
      )
      .andExpect(status().isForbidden());
    mvc
      .perform(
        post(api + "community/polls/" + poll + "/vote")
          .with(csrf())
          .header("Authorization", bearer)
          .contentType("application/json")
          .content("{\"choice\":\"Neutral\"}")
      )
      .andExpect(status().isConflict());
  }

  @Test
  void lifecycleIsolation() throws Exception {
    var first = login("activate");
    var day = java.time.LocalDate.now();
    var fixtures = Map.of(
      "exits",
      Map.of("reason", "Moving", "lastDay", day.plusDays(5).toString()),
      "planning",
      Map.of(
        "title",
        "Director",
        "department",
        "People",
        "horizon",
        day.plusYears(1).toString(),
        "budget",
        90,
        "seats",
        1
      ),
      "benefits",
      Map.of(
        "title",
        "Health",
        "eligibility",
        "All",
        "opens",
        day.minusDays(2).toString(),
        "closes",
        day.plusDays(2).toString(),
        "starts",
        day.plusDays(3).toString(),
        "ends",
        day.plusYears(1).toString(),
        "monthly",
        5
      )
    );
    for (var pair : fixtures.entrySet())
      mvc
        .perform(
          post(api + pair.getKey())
            .with(csrf())
            .header("Authorization", "Bearer " + first.token)
            .contentType("application/json")
            .content(mapper.writeValueAsBytes(pair.getValue()))
        )
        .andExpect(status().isOk());
    UUID id = transaction.execute(s -> {
      bind(a);
      return db.queryForObject("select id from benefit_plans", UUID.class);
    });
    var other = postToken(
      "sessions/switch",
      Map.of("company", b),
      first.token,
      null
    );
    String bearer = "Bearer " + other.token;
    for (var pair : Map.of(
      "planning",
      "targets",
      "exits",
      "rows",
      "benefits",
      "plans"
    ).entrySet())
      mvc
        .perform(get(api + pair.getKey()).header("Authorization", bearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$." + pair.getValue() + ".length()").value(0));
    mvc
      .perform(
        post(api + "benefits/" + id + "/enroll")
          .with(csrf())
          .header("Authorization", bearer)
          .contentType("application/json")
          .content("{\"dependents\":0}")
      )
      .andExpect(status().isConflict());
  }

  @Test
  void analyticsIsolation() throws Exception {
    var first = login("activate");
    var day = java.time.LocalDate.now().minusDays(1).toString();
    String bearer = "Bearer " + first.token;
    var result = mvc
      .perform(
        post(api + "analytics")
          .with(csrf())
          .header("Authorization", bearer)
          .contentType("application/json")
          .content(mapper.writeValueAsBytes(Map.of("start", day, "end", day)))
      )
      .andExpect(status().isOk())
      .andReturn();
    var id = mapper
      .readTree(result.getResponse().getContentAsString())
      .path("id")
      .asText();
    String download = api + "analytics/" + id + "/download";
    mvc
      .perform(
        post(download)
          .with(csrf())
          .header("Authorization", bearer)
          .contentType("application/json")
          .content("{\"format\":\"CSV\"}")
      )
      .andExpect(status().isOk());
    var other = postToken(
      "sessions/switch",
      Map.of("company", b),
      first.token,
      null
    );
    String second = "Bearer " + other.token;
    mvc
      .perform(get(api + "analytics").header("Authorization", second))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.history.length()").value(0));
    mvc
      .perform(
        post(download)
          .with(csrf())
          .header("Authorization", second)
          .contentType("application/json")
          .content("{\"format\":\"CSV\"}")
      )
      .andExpect(status().isForbidden());
  }

  @Test
  void platformControl() throws Exception {
    var key = UUID.randomUUID();
    var sql = "select provision_once(?,?,?,?,?)";
    UUID tenant = owner.queryForObject(
      sql,
      UUID.class,
      key,
      "new" + tag,
      "Company",
      "owner" + email,
      "Owner"
    );
    assertEquals(
      tenant,
      owner.queryForObject(
        sql,
        UUID.class,
        key,
        "new" + tag,
        "Company",
        "owner" + email,
        "Owner"
      )
    );
    assertThrows(org.springframework.dao.DataAccessException.class, () ->
      owner.queryForObject(
        sql,
        UUID.class,
        key,
        "new" + tag,
        "Changed",
        "owner" + email,
        "Owner"
      )
    );
    assertThrows(org.springframework.dao.DataAccessException.class, () ->
      db.queryForObject(
        sql,
        UUID.class,
        key,
        "new" + tag,
        "Company",
        "owner" + email,
        "Owner"
      )
    );
    var first = login("activate");
    String bearer = "Bearer " + first.token;
    mvc
      .perform(
        post(api + "subscription/trial")
          .with(csrf())
          .header("Authorization", bearer)
      )
      .andExpect(status().isOk());
    UUID invoice = UUID.randomUUID();
    mvc
      .perform(
        post(api + "subscription/invoices")
          .with(csrf())
          .header("Authorization", bearer)
          .contentType("application/json")
          .content(
            mapper.writeValueAsBytes(Map.of("tier", "Core", "id", invoice))
          )
      )
      .andExpect(status().isOk());
    var other = postToken(
      "sessions/switch",
      Map.of("company", b),
      first.token,
      null
    );
    String second = "Bearer " + other.token;
    mvc
      .perform(get(api + "subscription").header("Authorization", second))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.status").value("Unmanaged"))
      .andExpect(jsonPath("$.invoices.length()").value(0));
    mvc
      .perform(
        post(api + "subscription/invoices/" + invoice + "/void")
          .with(csrf())
          .header("Authorization", second)
      )
      .andExpect(status().isConflict());
    owner.queryForObject("select set_company_access(?,false)", Object.class, b);
    mvc
      .perform(
        post(api + "subscription/trial")
          .with(csrf())
          .header("Authorization", second)
      )
      .andExpect(status().isUnauthorized());
    owner.queryForObject("select set_company_access(?,true)", Object.class, b);
    mvc
      .perform(get(api + "subscription").header("Authorization", second))
      .andExpect(status().isUnauthorized());
  }

  @Test
  void integrationScope() throws Exception {
    var first = login("activate");
    String auth = "Bearer " + first.token;
    var issued = mvc
      .perform(
        post(api + "integrations/keys")
          .with(csrf())
          .header("Authorization", auth)
          .contentType("application/json")
          .content("{\"label\":\"Monitor\",\"days\":1}")
      )
      .andExpect(status().isOk())
      .andReturn();
    var data = mapper.readTree(issued.getResponse().getContentAsString());
    String key = data.path("secret").asText();
    mvc
      .perform(
        get(api + "integrations/status")
          .header("X-Company", "a" + tag)
          .header("X-Status-Key", key)
      )
      .andExpect(status().isOk());
    mvc
      .perform(
        get(api + "integrations/status")
          .header("X-Company", "b" + tag)
          .header("X-Status-Key", key)
      )
      .andExpect(status().isUnauthorized());
    UUID probe = UUID.randomUUID();
    transaction.executeWithoutResult(s -> {
      bind(a);
      db.update(
        "insert into integration_probes(id,author) select ?,id from employees",
        probe
      );
    });
    var other = postToken(
      "sessions/switch",
      Map.of("company", b),
      first.token,
      null
    );
    String second = "Bearer " + other.token;
    mvc
      .perform(get(api + "integrations").header("Authorization", second))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.keys.length()").value(0))
      .andExpect(jsonPath("$.probes.length()").value(0));
    mvc
      .perform(
        post(api + "integrations/keys/" + data.path("id").asText() + "/revoke")
          .with(csrf())
          .header("Authorization", second)
      )
      .andExpect(status().isConflict());
    mvc
      .perform(
        post(api + "integrations/probes/" + probe + "/review")
          .with(csrf())
          .header("Authorization", second)
          .contentType("application/json")
          .content("{\"outcome\":\"Cancelled\"}")
      )
      .andExpect(status().isConflict());
  }
}
