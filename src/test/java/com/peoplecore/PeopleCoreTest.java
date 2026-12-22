package com.peoplecore;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@org.springframework.test.context.ActiveProfiles("test")
@SpringBootTest(
  properties = {
    "spring.datasource.url=${TEST_URL:jdbc:h2:mem:test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE}",
    "spring.datasource.username=${TEST_USER:sa}",
    "spring.datasource.password=${TEST_PASSWORD:}",
    "springdoc.api-docs.enabled=true",
    "ADMIN_EMAIL=admin@example.test",
    "ADMIN_PASSWORD=test-password-123",
  }
)
@AutoConfigureMockMvc
class PeopleCoreTest {

  @Autowired
  MockMvc mvc;

  @Autowired
  JdbcTemplate db;

  static final String api = "/api/v1/";

  @BeforeEach
  void employee() {
    if (
      db.queryForObject(
        "select count(*) from employees where email='alice@example.test'",
        Integer.class
      ) == 0
    ) db.update(
      "insert into employees(name,email,department,title,joined,access_role,password_hash) values('Alice','alice@example.test','People','Assistant',current_date,'EMPLOYEE','!')"
    );
  }

  @Test
  void session() throws Exception {
    mvc
      .perform(get(api + "session"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.csrf").isString())
      .andExpect(jsonPath("$.demo").value(false));
    mvc.perform(get(api + "workspace")).andExpect(status().isUnauthorized());
    mvc
      .perform(
        post(api + "auth/login")
          .with(csrf())
          .param("username", "admin@example.test")
          .param("password", "test-password-123")
      )
      .andExpect(status().isNoContent());
    mvc
      .perform(
        post(api + "attendance/check-in").with(
          user("alice@example.test").roles("EMPLOYEE")
        )
      )
      .andExpect(status().isForbidden());
  }

  @Test
  void restrict() throws Exception {
    var alice = user("alice@example.test").roles("EMPLOYEE");
    mvc
      .perform(get(api + "workspace").with(alice))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.employees.length()").value(1))
      .andExpect(jsonPath("$.audit").doesNotExist())
      .andExpect(jsonPath("$.employees[0].password_hash").doesNotExist());
    mvc
      .perform(
        post(api + "payroll/generate")
          .with(alice)
          .with(csrf())
          .contentType("application/json")
          .content(
            """
            {"employee":1,"period":"2026-12","basic":500,"allowances":0,"deductions":0}
            """
          )
      )
      .andExpect(status().isForbidden());
  }

  @Test
  void attendance() throws Exception {
    var alice = user("alice@example.test").roles("EMPLOYEE");
    for (int code : new int[] { 200, 409 })
      mvc
        .perform(
          post(api + "attendance/check-in")
            .with(alice)
            .with(csrf())
        )
        .andExpect(status().is(code));
    mvc
      .perform(
        post(api + "attendance/check-out")
          .with(alice)
          .with(csrf())
      )
      .andExpect(status().isOk());
  }

  @Test
  void approvalRace() throws Exception {
    var monday = LocalDate.now()
      .with(java.time.temporal.TemporalAdjusters.firstDayOfYear())
      .with(java.time.temporal.TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
    String json = """
    {"starts":"%s","ends":"%s","kind":"Sick","reason":"Rest"}
    """.formatted(monday, monday.plusDays(6));
    for (int code : new int[] { 200, 409 })
      mvc
        .perform(
          post(api + "leaves")
            .with(user("alice@example.test").roles("EMPLOYEE"))
            .with(csrf())
            .contentType("application/json")
            .content(json)
        )
        .andExpect(status().is(code));
    assertEquals(
      5,
      db.queryForObject("select days from leaves", Integer.class)
    );
    long id = db.queryForObject("select id from leaves", Long.class);
    String endpoint = api + "leaves/" + id + "/approve";
    mvc
      .perform(
        patch(endpoint)
          .with(user("alice@example.test").roles("EMPLOYEE"))
          .with(csrf())
      )
      .andExpect(status().isConflict());
    try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
      var barrier = new CyclicBarrier(2);
      Callable<Integer> task = () -> {
        barrier.await();
        return mvc
          .perform(
            patch(endpoint)
              .with(user("admin@example.test").roles("ADMIN"))
              .with(csrf())
          )
          .andReturn()
          .getResponse()
          .getStatus();
      };
      var a = pool.submit(task);
      var b = pool.submit(task);
      assertEquals(
        java.util.Set.of(200, 409),
        java.util.Set.of(a.get(), b.get())
      );
    }
    assertEquals(
      -2400,
      db.queryForObject(
        "select sum(delta_minutes) from leave_ledger where request_id=?",
        Integer.class,
        id
      )
    );
    assertEquals(
      1,
      db.queryForObject(
        "select count(*) from leave_ledger where request_id=? and movement='Approved'",
        Integer.class,
        id
      )
    );
  }

  @Test
  void pay() {
    assertEquals(
      new BigDecimal("32000.10"),
      new com.peoplecore.payroll.Pay(
        1,
        "2026-12",
        new BigDecimal("30000.10"),
        new BigDecimal("5000"),
        new BigDecimal("3000")
      ).net()
    );
  }

  @Test
  void hire() throws Exception {
    var admin = user("admin@example.test").roles("ADMIN");
    mvc
      .perform(
        post(api + "jobs")
          .with(admin)
          .with(csrf())
          .contentType("application/json")
          .content(
            """
            {"title":"Coordinator","department":"People","location":"Remote"}
            """
          )
      )
      .andExpect(status().isOk());
    long job = db.queryForObject(
      "select id from jobs where title='Coordinator'",
      Long.class
    );
    String form = """
    {"job":%d,"name":"Test Hire","email":"new@example.test"}
    """.formatted(job);
    mvc
      .perform(
        post(api + "applications/manual")
          .with(admin)
          .with(csrf())
          .contentType("application/json")
          .content(form)
      )
      .andExpect(status().isOk());
    long id = db.queryForObject(
      "select id from applications where email='new@example.test'",
      Long.class
    );
    String hire = """
    {"application":%d,"name":"Test Hire","email":"new@example.test","title":"Coordinator","joined":"2026-12-01","department":"People","access_role":"EMPLOYEE","password":"test-password-123"}
    """.formatted(id);
    mvc
      .perform(
        post(api + "employees")
          .with(admin)
          .with(csrf())
          .contentType("application/json")
          .content(hire)
      )
      .andExpect(status().isConflict());
    assertEquals(
      0,
      db.queryForObject(
        "select count(*) from employees where email='new@example.test'",
        Integer.class
      )
    );
    for (String stage : java.util.List.of(
      "Under Review",
      "Shortlisted",
      "Interview",
      "Selected",
      "Offer Accepted",
      "Onboarding"
    )) {
      mvc
        .perform(
          patch(api + "applications/" + id + "/status")
            .with(admin)
            .with(csrf())
            .contentType("application/json")
            .content(
              """
               {"stage":"%s","interview":"%s"}
              """.formatted(stage, LocalDateTime.now().plusDays(1))
            )
        )
        .andExpect(status().isOk());
    }
    assertEquals(
      200,
      flow(
        "admin",
        "onboarding/templates",
        Map.of(
          "title",
          "New starter",
          "department",
          "People",
          "policy",
          "Read handbook",
          "agreement",
          "Terms",
          "hr_task",
          "Check identity",
          "it_task",
          "Set up access"
        )
      )
    );
    UUID template = db.queryForObject(
      "select id from joining_templates where title='New starter'",
      UUID.class
    );
    long officer = db.queryForObject(
      "select id from employees where email='admin@example.test'",
      Long.class
    );
    assertEquals(
      200,
      flow(
        "admin",
        "onboarding/plans",
        Map.of(
          "applicant",
          id,
          "template",
          template,
          "buddy",
          officer,
          "hr",
          officer,
          "it",
          officer,
          "equipment",
          "Laptop",
          "induction",
          LocalDateTime.now().plusDays(1).toString(),
          "probation",
          LocalDate.now().plusMonths(3).toString()
        )
      )
    );
    UUID plan = db.queryForObject(
      "select id from joining_plans where applicant=?",
      UUID.class,
      id
    );
    assertEquals(
      200,
      flow("admin", "onboarding/plans/" + plan + "/witness", Map.of())
    );
    mvc
      .perform(
        post(api + "employees")
          .with(admin)
          .with(csrf())
          .contentType("application/json")
          .content(hire)
      )
      .andExpect(status().isConflict());
    for (UUID task : db.queryForList(
      "select id from joining_tasks where plan_id=?",
      UUID.class,
      plan
    )) {
      assertEquals(409, flow("alice", "onboarding/tasks/" + task, Map.of()));
      assertEquals(200, flow("admin", "onboarding/tasks/" + task, Map.of()));
    }
    try (var pool = Executors.newFixedThreadPool(2)) {
      var start = new CyclicBarrier(2);
      Callable<Integer> convert = () -> {
        start.await(8, TimeUnit.SECONDS);
        return mvc
          .perform(
            post(api + "employees")
              .with(user("admin@example.test").roles("ADMIN"))
              .with(csrf())
              .contentType("application/json")
              .content(hire)
          )
          .andReturn()
          .getResponse()
          .getStatus();
      };
      var first = pool.submit(convert);
      var second = pool.submit(convert);
      assertEquals(200, first.get(15, TimeUnit.SECONDS));
      assertEquals(200, second.get(15, TimeUnit.SECONDS));
    }
    assertEquals(
      1,
      db.queryForObject(
        "select count(*) from private_documents where category='Agreement receipt' and applicant=?",
        Integer.class,
        id
      )
    );
    assertEquals(
      1,
      db.queryForObject(
        "select count(*) from employees e join applications a on e.id=a.employee_id where a.stage='Employee Created' and e.access_role='EMPLOYEE'",
        Integer.class
      )
    );
  }

  @Test
  void foundationContracts() throws Exception {
    for (String probe : java.util.List.of("liveness", "readiness"))
      mvc
        .perform(get("/actuator/health/" + probe))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"));
    var admin = user("admin@example.test").roles("ADMIN");
    mvc
      .perform(get("/v3/api-docs").with(admin))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.paths['/api/v1/employees'].get").exists());
    var result = mvc
      .perform(get(api + "employees"))
      .andExpect(status().isUnauthorized())
      .andExpect(
        content().contentTypeCompatibleWith("application/problem+json")
      )
      .andReturn()
      .getResponse();
    assertNotNull(result.getHeader("X-Request-ID"));
    assertTrue(
      result.getContentAsString().contains(result.getHeader("X-Request-ID"))
    );
    mvc
      .perform(
        get(api + "employees").with(
          user("alice@example.test").roles("EMPLOYEE")
        )
      )
      .andExpect(status().isForbidden());
    mvc
      .perform(get(api + "employees?limit=101").with(admin))
      .andExpect(status().isBadRequest())
      .andExpect(jsonPath("$.status").value(400));
    mvc
      .perform(get(api + "employees?limit=1").with(admin))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.items.length()").value(1))
      .andExpect(jsonPath("$.nextCursor").isNumber())
      .andExpect(jsonPath("$.items[0].email").doesNotExist());
  }

  @Test
  void importRollbackAndRetry() throws Exception {
    String csv =
      "name,email,department,title,joined\nLee,lee@example.test,People,Engineer,2026-01-02\n";
    var json = new com.fasterxml.jackson.databind.ObjectMapper();
    var admin = user("admin@example.test").roles("ADMIN");
    mvc
      .perform(
        post(api + "employees/import")
          .with(admin)
          .with(csrf())
          .contentType("application/json")
          .content(
            json.writeValueAsString(
              java.util.Map.of(
                "csv",
                csv + "Bad,no-email,Unknown,Tester,2026-01-01"
              )
            )
          )
      )
      .andExpect(status().isBadRequest());
    assertEquals(
      0,
      db.queryForObject(
        "select count(*) from employees where email='lee@example.test'",
        Integer.class
      )
    );
    for (int count : new int[] { 1, 0 })
      mvc
        .perform(
          post(api + "employees/import")
            .with(admin)
            .with(csrf())
            .contentType("application/json")
            .content(json.writeValueAsString(java.util.Map.of("csv", csv)))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.created").value(count))
        .andExpect(jsonPath("$.skipped").value(1 - count));
  }

  @Test
  void reportingAndHistory() throws Exception {
    var admin = user("admin@example.test").roles("ADMIN");
    Long alice = db.queryForObject(
      "select id from employees where email='alice@example.test'",
      Long.class
    );
    Long lead = db.queryForObject(
      "select id from employees where email='admin@example.test'",
      Long.class
    );
    for (int code : new int[] { 200, 409 })
      mvc
        .perform(
          post(api + "profiles/" + alice + "/assignment")
            .with(admin)
            .with(csrf())
            .contentType("application/json")
            .content(
              new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsBytes(
                java.util.Map.of(
                  "manager_id",
                  lead,
                  "employment_type",
                  "Permanent",
                  "revision",
                  0
                )
              )
            )
        )
        .andExpect(status().is(code));
    mvc
      .perform(
        post(api + "profiles/" + lead + "/assignment")
          .with(admin)
          .with(csrf())
          .contentType("application/json")
          .content(
            new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsBytes(
              java.util.Map.of(
                "manager_id",
                alice,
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
        patch(api + "employees/" + alice)
          .with(admin)
          .with(csrf())
          .contentType("application/json")
          .content(
            """
            {"revision":1,"name":"Alice","email":"alice@example.test","department":"People","title":"Senior Assistant","joined":"2026-01-01","access_role":"EMPLOYEE"}
            """
          )
      )
      .andExpect(status().isOk());
    mvc
      .perform(get(api + "profiles/" + alice).with(admin))
      .andExpect(status().isOk())
      .andExpect(
        jsonPath("$.history[0].details").value(
          org.hamcrest.Matchers.containsString("Senior Assistant")
        )
      );
  }

  @Test
  void privateProfile() throws Exception {
    var employee = user("alice@example.test").roles("EMPLOYEE");
    Long alice = db.queryForObject(
      "select id from employees where email='alice@example.test'",
      Long.class
    );
    var admin = user("admin@example.test").roles("ADMIN");
    mvc
      .perform(get(api + "profiles/1").with(employee))
      .andExpect(status().isForbidden());
    mvc
      .perform(
        post(api + "profiles/me/changes")
          .with(employee)
          .with(csrf())
          .contentType("application/json")
          .content(
            new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsBytes(
              java.util.Map.of("emergency", "private fixture")
            )
          )
      )
      .andExpect(status().isOk());
    Long change = db.queryForObject(
      "select id from profile_changes where employee=?",
      Long.class,
      alice
    );
    mvc
      .perform(
        post(api + "profiles/changes/" + change + "/Approved")
          .with(employee)
          .with(csrf())
      )
      .andExpect(status().isForbidden());
    for (int code : new int[] { 200, 409 })
      mvc
        .perform(
          post(api + "profiles/changes/" + change + "/Approved")
            .with(admin)
            .with(csrf())
        )
        .andExpect(status().is(code));
    mvc
      .perform(get(api + "workspace").with(admin))
      .andExpect(
        content().string(
          org.hamcrest.Matchers.not(
            org.hamcrest.Matchers.containsString("private fixture")
          )
        )
      );
    mvc
      .perform(get(api + "profiles/" + alice).with(employee))
      .andExpect(jsonPath("$.current[0].emergency").value("private fixture"));
  }

  @Test
  void organizationBoundaries() throws Exception {
    var admin = user("admin@example.test").roles("ADMIN");
    var alice = user("alice@example.test").roles("EMPLOYEE");
    String settings = """
    {"display_name":"Studio","working_days":[1,2,3,4,5],"zone":"Asia/Kolkata","currency":"INR","prefix":"PC","fiscal_start":4}
    """;
    mvc
      .perform(
        post(api + "organization/settings")
          .with(alice)
          .with(csrf())
          .contentType("application/json")
          .content(settings)
      )
      .andExpect(status().isForbidden());
    mvc
      .perform(
        post(api + "organization/settings")
          .with(admin)
          .with(csrf())
          .contentType("application/json")
          .content(settings)
      )
      .andExpect(status().isOk());
    mvc
      .perform(get(api + "workspace").with(alice))
      .andExpect(jsonPath("$.settings.display_name").value("Studio"));
    mvc
      .perform(
        post(api + "departments")
          .with(admin)
          .with(csrf())
          .contentType("application/json")
          .content(
            """
            {"name":"Talent","parent":"People"}
            """
          )
      )
      .andExpect(status().isOk());
    mvc
      .perform(
        patch(api + "departments")
          .with(admin)
          .with(csrf())
          .contentType("application/json")
          .content(
            """
            {"name":"People","parent":"Talent"}
            """
          )
      )
      .andExpect(status().isConflict());
    var id = db.queryForObject(
      "select id from employees where email='alice@example.test'",
      Long.class
    );
    mvc
      .perform(
        post(api + "profiles/" + id + "/records")
          .with(admin)
          .with(csrf())
          .contentType("application/json")
          .content(
            """
            {"kind":"Bank ending","details":"123456789","effective":"2026-01-01"}
            """
          )
      )
      .andExpect(status().isConflict());
    mvc
      .perform(
        post(api + "profiles/" + id + "/records")
          .with(admin)
          .with(csrf())
          .contentType("application/json")
          .content(
            """
            {"kind":"Salary revision","details":"Annual review","amount":450000,"effective":"2026-01-01"}
            """
          )
      )
      .andExpect(status().isOk());
    mvc
      .perform(get(api + "profiles/" + id).with(alice))
      .andExpect(jsonPath("$.records[0].currency").value("INR"));
    mvc
      .perform(get(api + "workspace").with(admin))
      .andExpect(
        content().string(
          org.hamcrest.Matchers.not(
            org.hamcrest.Matchers.containsString("Annual review")
          )
        )
      );
  }

  @Autowired
  com.peoplecore.workflow.DeliveryWorker worker;

  private int flow(String actor, String path, Object body) throws Exception {
    String role = switch (actor) {
      case "admin" -> "ADMIN";
      case "alice" -> "EMPLOYEE";
      case "manager" -> "MANAGER";
      default -> "HR";
    };
    return mvc
      .perform(
        post(api + path)
          .with(csrf())
          .with(user(actor + "@example.test").roles(role))
          .contentType("application/json")
          .content(
            new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsBytes(
              body
            )
          )
      )
      .andReturn()
      .getResponse()
      .getStatus();
  }

  @Test
  void parallelWorkflow() throws Exception {
    for (String name : List.of("manager", "first", "other"))
      db.update(
        "insert into employees(name,email,department,title,joined,access_role,password_hash) values(?,?,'People','Staff',current_date,?,'!')",
        name,
        name + "@example.test",
        name.equals("manager") ? "MANAGER" : "HR"
      );
    var rule = Map.of(
      "label",
      "Purchase",
      "route",
      "MANAGER+HR",
      "hours",
      4,
      "threshold",
      500
    );
    assertEquals(403, flow("alice", "approvals/rules", rule));
    assertEquals(200, flow("admin", "approvals/rules", rule));
    assertEquals(409, flow("admin", "approvals/rules", rule));
    var id = UUID.randomUUID();
    var input = Map.of(
      "id",
      id,
      "subject",
      "Laptop",
      "amount",
      500,
      "rule",
      db.queryForObject(
        "select id from flow_rules where label='Purchase'",
        UUID.class
      )
    );
    assertEquals(200, flow("alice", "approvals", input));
    assertEquals(200, flow("alice", "approvals", input));
    assertEquals(
      200,
      flow(
        "admin",
        "approvals/rules",
        Map.of("label", "Purchase", "route", "ADMIN", "hours", 2, "version", 1)
      )
    );
    String base = "approvals/" + id + "/tasks/";
    var yes = Map.of("action", "Approved", "note", "OK");
    var sql =
      "select id from flow_tasks where request_id=? and required_role=?";
    UUID hr = db.queryForObject(sql, UUID.class, id, "HR");
    var manager = base + db.queryForObject(sql, UUID.class, id, "MANAGER");
    var admin = base + db.queryForObject(sql, UUID.class, id, "ADMIN");
    assertEquals(409, flow("admin", admin, yes));
    assertEquals(409, flow("alice", base + hr, yes));
    long other = db.queryForObject(
      "select id from employees where email='other@example.test'",
      Long.class
    );
    mvc
      .perform(
        get(api + "approvals/tasks/" + hr + "/delegates").with(
          user("first@example.test").roles("HR")
        )
      )
      .andExpect(jsonPath("$[0].id").value(other));
    mvc
      .perform(
        get(api + "approvals/tasks/" + hr + "/delegates").with(
          user("alice@example.test").roles("EMPLOYEE")
        )
      )
      .andExpect(jsonPath("$.length()").value(0));
    assertEquals(
      200,
      flow(
        "first",
        base + hr,
        Map.of(
          "action",
          "Delegated",
          "note",
          "Cover",
          "delegate",
          other,
          "expires",
          OffsetDateTime.now().plusHours(2).toString()
        )
      )
    );
    assertEquals(409, flow("first", base + hr, yes));
    mvc
      .perform(
        get(api + "approvals").with(user("other@example.test").roles("HR"))
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.requests[0].version").value(1));
    db.update(
      "update flow_tasks set expires=?,due=? where id=?",
      OffsetDateTime.now().minusMinutes(5),
      OffsetDateTime.now().minusMinutes(1),
      hr
    );
    worker.tick();
    worker.tick();
    assertEquals(
      1,
      db.queryForObject(
        "select count(*) from notices where event_key=?",
        Integer.class,
        "late:" + hr
      )
    );
    assertEquals(409, flow("other", base + hr, yes));
    try (var pool = Executors.newFixedThreadPool(3)) {
      var go = new CountDownLatch(1);
      var a = pool.submit(() -> {
        go.await();
        return flow("first", base + hr, yes);
      });
      var b = pool.submit(() -> {
        go.await();
        return flow("manager", manager, yes);
      });
      var c = pool.submit(() -> {
        go.await();
        return flow("manager", manager, yes);
      });
      go.countDown();
      assertEquals(200, a.get());
      assertEquals(Set.of(200, 409), Set.of(b.get(), c.get()));
    }
    assertEquals(200, flow("admin", admin, yes));
    assertEquals(409, flow("admin", admin, yes));
    assertEquals(
      1,
      db.queryForObject(
        "select count(*) from notices where event_key=?",
        Integer.class,
        "result:" + id
      )
    );
    mvc
      .perform(
        get(api + "approvals/" + id + "/history").with(
          user("alice@example.test").roles("EMPLOYEE")
        )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.length()").value(6));
    assertEquals(
      200,
      flow(
        "alice",
        "notifications/" +
          db.queryForObject(
            "select id from notices where event_key=?",
            UUID.class,
            "result:" + id
          ) +
          "/read",
        Map.of()
      )
    );
  }

  @Test
  void cancellationAndRejection() throws Exception {
    assertEquals(
      200,
      flow(
        "admin",
        "approvals/rules",
        Map.of("label", "Basic", "route", "ADMIN", "hours", 1)
      )
    );
    for (boolean cancel : List.of(true, false)) {
      var id = UUID.randomUUID();
      var body = Map.of(
        "id",
        id,
        "subject",
        "Access",
        "amount",
        0,
        "rule",
        db.queryForObject(
          "select id from flow_rules where label='Basic'",
          UUID.class
        )
      );
      assertEquals(409, flow("admin", "approvals", body));
      assertEquals(200, flow("alice", "approvals", body));
      String base = "approvals/" + id;
      assertEquals(409, flow("admin", base + "/cancel", Map.of()));
      if (cancel) assertEquals(200, flow("alice", base + "/cancel", Map.of()));
      var task =
        base +
        "/tasks/" +
        db.queryForObject(
          "select id from flow_tasks where request_id=?",
          UUID.class,
          id
        );
      assertEquals(
        cancel ? 409 : 200,
        flow("admin", task, Map.of("action", "Rejected", "note", "Incomplete"))
      );
      assertEquals(
        cancel ? "Cancelled" : "Rejected",
        db.queryForObject(
          "select state from flow_requests where id=?",
          String.class,
          id
        )
      );
    }
  }

  @Test
  void announcementScheduleAndReplay() throws Exception {
    var id = UUID.randomUUID();
    var date = OffsetDateTime.now().plusDays(1);
    var path = "notifications/announce";
    var input = Map.of(
      "id",
      id,
      "message",
      "Staff meeting",
      "at",
      date.toString()
    );
    assertEquals(403, flow("alice", path, input));
    assertEquals(200, flow("admin", path, input));
    assertEquals(200, flow("admin", path, input));
    assertEquals(
      409,
      flow(
        "admin",
        path,
        Map.of(
          "id",
          id,
          "message",
          "Staff meeting",
          "at",
          date.plusHours(1).toString()
        )
      )
    );
    var note = db.queryForObject(
      "select id from notices where message='Staff meeting' and recipient=(select id from employees where email='alice@example.test')",
      UUID.class
    );
    String read = "notifications/" + note + "/read";
    assertEquals(409, flow("alice", read, Map.of()));
    db.update(
      "update notices set available=? where id=?",
      OffsetDateTime.now().minusMinutes(1),
      note
    );
    assertEquals(409, flow("admin", read, Map.of()));
    assertEquals(200, flow("alice", read, Map.of()));
    assertEquals(200, flow("alice", read, Map.of()));
  }

  private final com.fasterxml.jackson.databind.ObjectMapper json =
    new com.fasterxml.jackson.databind.ObjectMapper();

  private com.fasterxml.jackson.databind.JsonNode publicPost(
    String path,
    Object body,
    int expected
  ) throws Exception {
    var res = mvc
      .perform(
        post(api + path)
          .with(csrf())
          .contentType("application/json")
          .content(json.writeValueAsBytes(body))
      )
      .andExpect(status().is(expected))
      .andReturn()
      .getResponse();
    return json.readTree(res.getContentAsByteArray());
  }

  @Test
  void candidateExam() throws Exception {
    var admin = user("admin@example.test").roles("ADMIN");
    assertEquals(
      200,
      flow(
        "admin",
        "jobs",
        Map.of(
          "title",
          "Test analyst",
          "department",
          "People",
          "location",
          "Remote"
        )
      )
    );
    long job = db.queryForObject(
      "select id from jobs where title='Test analyst'",
      Long.class
    );
    long me = db.queryForObject(
      "select id from employees where email='admin@example.test'",
      Long.class
    );
    var apply = Map.of(
      "job",
      job,
      "name",
      "Case",
      "email",
      "case@example.test"
    );
    String code = publicPost("careers", apply, 200).get("code").asText();
    publicPost("careers", apply, 409);
    long id = db.queryForObject(
      "select id from applications where job=?",
      Long.class,
      job
    );
    String base = "applications/" + id;
    String portal = "careers/portal";
    publicPost(portal, Map.of("code", code + "X", "action", "view"), 403);
    assertEquals(
      403,
      flow("alice", base + "/events", Map.of("kind", "Message", "text", "Hi"))
    );
    assertEquals(
      200,
      flow(
        "admin",
        base + "/events",
        Map.of("kind", "Note", "text", "Private feedback")
      )
    );
    assertEquals(
      200,
      flow(
        "admin",
        base + "/events",
        Map.of("kind", "Message", "text", "Welcome")
      )
    );
    var choice = Map.of(
      "kind",
      "MCQ",
      "section",
      "Numbers",
      "prompt",
      "Two plus two",
      "options",
      List.of("3", "4"),
      "correct",
      1
    );
    var written = Map.of(
      "kind",
      "Coding",
      "section",
      "Logic",
      "prompt",
      "Describe a loop",
      "options",
      List.of()
    );
    for (String title : List.of("Mixed", "Late")) {
      assertEquals(
        200,
        flow(
          "admin",
          "applications/tests",
          Map.of(
            "title",
            title,
            "minutes",
            5,
            "pass_percent",
            75,
            "penalty",
            20,
            "questions",
            List.of(choice, written)
          )
        )
      );
      var assessment = db.queryForObject(
        "select id from assessment_bank where title=?",
        UUID.class,
        title
      );
      var invite = Map.of("assessment", assessment, "evaluator", me, "days", 3);
      assertEquals(200, flow("admin", base + "/invite", invite));
      assertEquals(409, flow("admin", base + "/invite", invite));
      var attempt = db.queryForObject(
        "select id from test_attempts where applicant=? and assessment=?",
        UUID.class,
        id,
        assessment
      );
      var start = Map.of("code", code, "action", "start", "test", attempt);
      var view = publicPost(portal, start, 200);
      assertFalse(view.toString().contains("correct"));
      assertFalse(view.toString().contains("Private feedback"));
      assertTrue(view.toString().contains("Welcome"));
      var items = view.findValue("items");
      List<String> answers = new ArrayList<>();
      for (var q : items)
        answers.add(
          q.get("kind").asText().equals("MCQ") ? "1" : "for each item"
        );
      var submit = Map.of(
        "code",
        code,
        "action",
        "submit",
        "test",
        attempt,
        "answers",
        answers
      );
      if (title.equals("Late")) {
        db.update(
          "update test_attempts set deadline=? where id=?",
          OffsetDateTime.now().minusMinutes(1),
          attempt
        );
        publicPost(portal, submit, 409);
        assertNull(
          db.queryForObject(
            "select submitted from test_attempts where id=?",
            Object.class,
            attempt
          )
        );
      } else {
        publicPost(portal, start, 409);
        try (var pool = Executors.newFixedThreadPool(2)) {
          var startTogether = new CyclicBarrier(2);
          Callable<Integer> send = () -> {
            startTogether.await(10, TimeUnit.SECONDS);
            return mvc
              .perform(
                post(api + portal)
                  .with(csrf())
                  .contentType("application/json")
                  .content(json.writeValueAsBytes(submit))
              )
              .andReturn()
              .getResponse()
              .getStatus();
          };
          var a = pool.submit(send);
          var b = pool.submit(send);
          assertEquals(
            Set.of(200, 409),
            Set.of(a.get(15, TimeUnit.SECONDS), b.get(15, TimeUnit.SECONDS))
          );
        }
        assertEquals(
          1,
          db.queryForObject(
            "select count(*) from hiring_events where applicant=? and kind='Assessment submitted'",
            Integer.class,
            id
          )
        );
        var grade = Map.of("test", attempt, "points", 50, "review", "Clear");
        assertEquals(200, flow("admin", base + "/grade", grade));
        assertEquals(409, flow("admin", base + "/grade", grade));
        assertEquals(
          75,
          db.queryForObject(
            "select score from test_attempts where id=?",
            Integer.class,
            attempt
          )
        );
      }
    }
    mvc
      .perform(get(api + base).with(admin))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.tests.length()").value(2));
    mvc
      .perform(get(api + "workspace").with(admin))
      .andExpect(jsonPath("$.applications[*].portal_hash").doesNotExist());
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void internalAndOffers() throws Exception {
    db.update(
      "insert into employees(name,email,department,title,joined,access_role,password_hash) values('Approver','approver@example.test','People','Lead',current_date,'HR','!')"
    );
    assertEquals(
      200,
      flow(
        "admin",
        "jobs",
        Map.of(
          "title",
          "Internal",
          "department",
          "People",
          "location",
          "Pune",
          "internal_only",
          true,
          "budget",
          15000
        )
      )
    );
    long job = db.queryForObject(
      "select id from jobs where title='Internal'",
      Long.class
    );
    assertEquals(
      409,
      flow("admin", "jobs/" + job + "/manage", Map.of("action", "approve"))
    );
    mvc
      .perform(
        post(api + "jobs/" + job + "/manage")
          .with(user("approver@example.test").roles("HR"))
          .with(csrf())
          .contentType("application/json")
          .content("{\"action\":\"approve\"}")
      )
      .andExpect(status().isOk());
    var input = Map.of(
      "job",
      job,
      "email",
      "alice@example.test",
      "name",
      "Alice"
    );
    publicPost("careers", input, 409);
    var res = mvc
      .perform(
        post(api + "internal-jobs")
          .with(user("alice@example.test").roles("EMPLOYEE"))
          .with(csrf())
          .contentType("application/json")
          .content(json.writeValueAsBytes(input))
      )
      .andExpect(status().isOk())
      .andReturn()
      .getResponse();
    String code = json
      .readTree(res.getContentAsByteArray())
      .get("code")
      .asText();
    long id = db.queryForObject(
      "select id from applications where job=?",
      Long.class,
      job
    );
    db.update("update applications set stage='Selected' where id=?", id);
    String path = "applications/" + id + "/events";
    assertEquals(
      200,
      flow("admin", path, Map.of("kind", "Offer", "text", "Offer terms"))
    );
    assertEquals(
      409,
      flow(
        "admin",
        path,
        Map.of("kind", "Approve", "text", "Reviewed", "verified", true)
      )
    );
    mvc
      .perform(
        post(api + path)
          .with(user("approver@example.test").roles("HR"))
          .with(csrf())
          .contentType("application/json")
          .content(
            "{\"kind\":\"Approve\",\"text\":\"Reviewed\",\"verified\":true}"
          )
      )
      .andExpect(status().isOk());
    var accept = Map.of("code", code, "action", "accept");
    assertEquals(
      "Offer Accepted",
      publicPost("careers/portal", accept, 200).get("stage").asText()
    );
    publicPost("careers/portal", accept, 409);
  }

  @Test
  void agencyAndScreeningRules() throws Exception {
    var agency = Map.of(
      "name",
      "Talent House",
      "contact",
      "agency@example.test"
    );
    assertEquals(403, flow("alice", "jobs/agencies", agency));
    assertEquals(200, flow("admin", "jobs/agencies", agency));
    UUID agencyId = db.queryForObject(
      "select id from hiring_agencies where name='Talent House'",
      UUID.class
    );
    assertEquals(
      200,
      flow(
        "admin",
        "jobs",
        Map.of(
          "title",
          "Coordinator II",
          "department",
          "People",
          "location",
          "Chennai",
          "min_rounds",
          1
        )
      )
    );
    long job = db.queryForObject(
      "select id from jobs where title='Coordinator II'",
      Long.class
    );
    assertEquals(
      200,
      flow(
        "admin",
        "applications/manual",
        Map.of(
          "name",
          "Interviewee",
          "email",
          "interviewee@example.test",
          "job",
          job,
          "agency",
          agencyId
        )
      )
    );
    long id = db.queryForObject(
      "select id from applications where job=? and source_name='Talent House'",
      Long.class,
      job
    );
    String path = "applications/" + id;
    assertEquals(
      200,
      flow("admin", "jobs/agencies/" + agencyId + "/archive", Map.of())
    );
    assertEquals(
      409,
      flow(
        "admin",
        "applications/manual",
        Map.of(
          "name",
          "Interviewee",
          "email",
          "second@example.test",
          "job",
          job,
          "agency",
          agencyId
        )
      )
    );
    db.update(
      "insert into employees(name,email,department,title,joined,access_role,password_hash) values('Recruiter','broker@example.test','People','Lead',current_date,'RECRUITER','!')"
    );
    mvc
      .perform(
        get(api + path).with(user("broker@example.test").roles("RECRUITER"))
      )
      .andExpect(status().isConflict());
    var admin = user("admin@example.test").roles("ADMIN");
    for (String stage : List.of(
      "Under Review",
      "Shortlisted",
      "Interview",
      "Selected"
    )) {
      mvc
        .perform(
          patch(api + path + "/status")
            .with(admin)
            .with(csrf())
            .contentType("application/json")
            .content(
              json.writeValueAsBytes(
                Map.of(
                  "stage",
                  stage,
                  "label",
                  "Technical",
                  "panel",
                  "Team",
                  "interview",
                  LocalDateTime.now().plusDays(1).toString()
                )
              )
            )
        )
        .andExpect(status().is(stage.equals("Selected") ? 409 : 200));
    }
    var round = db.queryForObject(
      "select id from interview_rounds where applicant=?",
      UUID.class,
      id
    );
    var feedback = Map.of(
      "kind",
      "Scorecard",
      "text",
      "Strong",
      "rating",
      5,
      "round",
      round
    );
    assertEquals(200, flow("admin", path + "/events", feedback));
    assertEquals(409, flow("admin", path + "/events", feedback));
    mvc
      .perform(
        patch(api + path + "/status")
          .with(admin)
          .with(csrf())
          .contentType("application/json")
          .content("{\"stage\":\"Selected\"}")
      )
      .andExpect(status().isOk());
  }

  @Test
  void privateDocuments() throws Exception {
    long alice = db.queryForObject(
      "select id from employees where email='alice@example.test'",
      Long.class
    );
    var employee = user("alice@example.test").roles("EMPLOYEE");
    var admin = user("admin@example.test").roles("ADMIN");
    var metadata = new org.springframework.mock.web.MockMultipartFile(
      "metadata",
      "metadata",
      "application/json",
      json.writeValueAsBytes(
        Map.of("employee", alice, "title", "Identity", "category", "Personal")
      )
    );
    mvc
      .perform(
        multipart(api + "documents")
          .file("file", "not pdf".getBytes())
          .file(metadata)
          .with(employee)
          .with(csrf())
      )
      .andExpect(status().isConflict());
    var file = new org.springframework.mock.web.MockMultipartFile(
      "file",
      "record.pdf",
      "application/pdf",
      "%PDF-1.7\n%%EOF".getBytes()
    );
    UUID id = json.readValue(
      mvc
        .perform(
          multipart(api + "documents")
            .file(metadata)
            .file(file)
            .with(employee)
            .with(csrf())
        )
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsByteArray(),
      UUID.class
    );
    var path = "documents/" + id + "/";
    assertEquals(409, flow("admin", path + "download", Map.of()));
    assertEquals(409, flow("admin", path + "approve", Map.of()));
    assertEquals(409, flow("alice", path + "download", Map.of()));
    db.update("update private_documents set state='Review' where id=?", id);
    assertEquals(409, flow("alice", path + "download", Map.of()));
    assertEquals(200, flow("admin", path + "approve", Map.of()));
    mvc
      .perform(
        post(api + path + "download")
          .with(employee)
          .with(csrf())
      )
      .andExpect(status().isOk())
      .andExpect(header().string("Cache-Control", "no-store"))
      .andExpect(content().bytes(file.getBytes()));
    mvc
      .perform(get(api + path + "history").with(admin))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$[0].action_name").value("Downloaded"));
    assertEquals(
      200,
      flow(
        "admin",
        "documents/letters",
        Map.of(
          "employee",
          alice,
          "category",
          "Appointment letter",
          "title",
          "Welcome",
          "body",
          "Hello {{name}}"
        )
      )
    );
    UUID letter = db.queryForObject(
      "select id from private_documents where title='Welcome'",
      UUID.class
    );
    assertEquals(
      409,
      flow("admin", "documents/" + letter + "/approve", Map.of())
    );
    assertEquals(
      200,
      flow(
        "admin",
        "documents/letters",
        Map.of(
          "employee",
          alice,
          "category",
          "Appointment letter",
          "title",
          "Welcome",
          "body",
          "Hello {{name}} again",
          "previous",
          letter
        )
      )
    );
    assertEquals(
      2,
      db.queryForObject(
        "select count(*) from private_documents where family=?",
        Integer.class,
        letter
      )
    );
  }

  @Test
  void punchRace() throws Exception {
    try (var pool = Executors.newFixedThreadPool(2)) {
      Callable<Integer> punch = () ->
        flow("alice", "attendance/check-in", Map.of("remote", true));
      var results = new ArrayList<Integer>();
      for (var f : pool.invokeAll(List.of(punch, punch))) results.add(f.get());
      Collections.sort(results);
      assertEquals(List.of(200, 409), results);
    }
    assertEquals(200, flow("alice", "attendance/pause", Map.of()));
    assertEquals(409, flow("alice", "attendance/check-out", Map.of()));
    assertEquals(200, flow("alice", "attendance/resume", Map.of()));
    assertEquals(200, flow("alice", "attendance/check-out", Map.of()));
    assertEquals(200, flow("alice", "attendance/check-in", Map.of()));
    assertEquals(200, flow("alice", "attendance/check-out", Map.of()));
    mvc
      .perform(
        get(api + "attendance").with(
          user("alice@example.test").roles("EMPLOYEE")
        )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.current.length()").value(0))
      .andExpect(jsonPath("$.sessions[1]").exists());
  }

  @Test
  void rosterAndCorrections() throws Exception {
    var alice = db.queryForObject(
      "select id from employees where email='alice@example.test'",
      Long.class
    );
    var day = LocalDate.now()
      .plusDays(62)
      .with(java.time.temporal.TemporalAdjusters.next(DayOfWeek.MONDAY));
    var roster = new HashMap<String, Object>(
      Map.of(
        "employees",
        List.of(alice),
        "from",
        day.toString(),
        "through",
        day.toString(),
        "start",
        "22:00",
        "end",
        "06:00",
        "rest",
        30,
        "includeOff",
        true
      )
    );
    assertEquals(403, flow("alice", "attendance/roster", roster));
    assertEquals(
      200,
      flow(
        "admin",
        "attendance/events",
        Map.of(
          "category",
          "Holiday",
          "title",
          "Closure",
          "day",
          day.toString(),
          "office",
          ""
        )
      )
    );
    roster.put("includeOff", false);
    assertEquals(409, flow("admin", "attendance/roster", roster));
    roster.put("includeOff", true);
    for (int i = 0; i < 2; i++) assertEquals(
      200,
      flow("admin", "attendance/roster", roster)
    );
    roster.put("from", day.plusDays(1).toString());
    roster.put("through", day.plusDays(1).toString());
    roster.put("start", "05:00");
    assertEquals(409, flow("admin", "attendance/roster", roster));
    var shift = Map.of(
      "category",
      "Shift",
      "reason",
      "Training",
      "day",
      day.toString(),
      "start",
      day + "T21:00",
      "end",
      day.plusDays(1) + "T05:00"
    );
    assertEquals(200, flow("alice", "attendance/requests", shift));
    var request =
      "attendance/requests/" +
      db.queryForObject(
        "select id from time_changes where employee=? and work_day=?",
        UUID.class,
        alice,
        day
      ) +
      "/approve";
    assertEquals(409, flow("alice", request, Map.of()));
    assertEquals(200, flow("admin", request, Map.of()));
    assertEquals(
      2,
      db.queryForObject(
        "select count(*) from roster where employee=? and work_day=?",
        Integer.class,
        alice,
        day
      )
    );
    var past = LocalDate.now().minusDays(10);
    var manual = Map.of(
      "category",
      "Manual",
      "reason",
      "Offline",
      "day",
      past.toString(),
      "start",
      past + "T22:00",
      "end",
      past.plusDays(1) + "T06:00"
    );
    assertEquals(200, flow("alice", "attendance/requests", manual));
    var close = Map.of("through", past.toString());
    assertEquals(409, flow("admin", "attendance/close", close));
    request =
      "attendance/requests/" +
      db.queryForObject(
        "select id from time_changes where employee=? and work_day=?",
        UUID.class,
        alice,
        past
      ) +
      "/approve";
    assertEquals(200, flow("admin", request, Map.of()));
    assertEquals(409, flow("admin", request, Map.of()));
    assertEquals(
      480,
      db.queryForObject(
        "select minutes_worked from attendance where employee=? and work_day=?",
        Integer.class,
        alice,
        past
      )
    );
    assertEquals(200, flow("admin", "attendance/close", close));
    assertEquals(409, flow("alice", "attendance/requests", manual));
  }

  private int leaveDecision(
    String actor,
    String role,
    long id,
    String action
  ) throws Exception {
    return mvc
      .perform(
        patch(api + "leaves/" + id + "/" + action)
          .with(user(actor + "@example.test").roles(role))
          .with(csrf())
      )
      .andReturn()
      .getResponse()
      .getStatus();
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void leaveReviewAndLedger() throws Exception {
    var day = LocalDate.now()
      .plusDays(1)
      .with(java.time.temporal.TemporalAdjusters.nextOrSame(DayOfWeek.TUESDAY));
    for (String name : List.of("leadone", "leadtwo"))
      db.update(
        "insert into employees(name,email,department,title,joined,access_role,password_hash) values(?,?,'People','Lead',current_date,'MANAGER','!')",
        name,
        name + "@example.test"
      );
    var policy = new HashMap<String, Object>(
      Map.of(
        "kind",
        "Flex",
        "allowance",
        1,
        "effective",
        LocalDate.now().toString(),
        "twoStep",
        true,
        "probationAllowed",
        true
      )
    );
    assertEquals(403, flow("alice", "leaves/policies", policy));
    assertEquals(200, flow("admin", "leaves/policies", policy));
    var body = Map.of(
      "kind",
      "Flex",
      "starts",
      day.toString(),
      "ends",
      day.toString(),
      "hours",
      4,
      "reason",
      "Test"
    );
    assertEquals(200, flow("alice", "leaves", body));
    long id = db.queryForObject(
      "select id from leaves where kind='Flex'",
      Long.class
    );
    policy.put("effective", day.toString());
    policy.put("twoStep", false);
    assertEquals(200, flow("admin", "leaves/policies", policy));
    assertEquals(409, leaveDecision("admin", "ADMIN", id, "approve"));
    long delegate = db.queryForObject(
      "select id from employees where email='leadtwo@example.test'",
      Long.class
    );
    mvc
      .perform(
        post(api + "leaves/" + id + "/delegate")
          .with(user("leadone@example.test").roles("MANAGER"))
          .with(csrf())
          .contentType("application/json")
          .content(
            "{\"employee\":" +
              delegate +
              ",\"until\":\"" +
              LocalDate.now() +
              "\"}"
          )
      )
      .andExpect(status().isOk());
    assertEquals(409, leaveDecision("leadone", "MANAGER", id, "approve"));
    assertEquals(200, leaveDecision("leadtwo", "MANAGER", id, "approve"));
    assertEquals(
      "Pending",
      db.queryForObject(
        "select status from leaves where id=?",
        String.class,
        id
      )
    );
    assertEquals(200, leaveDecision("admin", "ADMIN", id, "approve"));
    assertEquals(
      -240,
      db.queryForObject(
        "select sum(delta_minutes) from leave_ledger where request_id=?",
        Integer.class,
        id
      )
    );
    assertEquals(200, leaveDecision("alice", "EMPLOYEE", id, "cancel"));
    assertEquals(409, leaveDecision("alice", "EMPLOYEE", id, "cancel"));
    assertEquals(
      0,
      db.queryForObject(
        "select sum(delta_minutes) from leave_ledger where request_id=?",
        Integer.class,
        id
      )
    );
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void leaveCreditAndHoliday() throws Exception {
    var today = LocalDate.now();
    long emp = db.queryForObject(
      "select id from employees where email='alice@example.test'",
      Long.class
    );
    var p = Map.of(
      "kind",
      "Comp",
      "effective",
      today.toString(),
      "allowance",
      0,
      "probationAllowed",
      true
    );
    assertEquals(200, flow("admin", "leaves/policies", p));
    var day = today.with(
      java.time.temporal.TemporalAdjusters.nextOrSame(DayOfWeek.THURSDAY)
    );
    var leave = Map.of(
      "kind",
      "Comp",
      "starts",
      day.toString(),
      "ends",
      day.toString(),
      "reason",
      "Test"
    );
    assertEquals(409, flow("alice", "leaves", leave));
    var credit = Map.of(
      "employee",
      emp,
      "kind",
      "Comp",
      "days",
      1,
      "id",
      UUID.randomUUID().toString()
    );
    for (int i = 0; i < 2; i++) assertEquals(
      200,
      flow("admin", "leaves/credits", credit)
    );
    assertEquals(
      480,
      db.queryForObject(
        "select sum(delta_minutes) from leave_ledger where kind='Comp'",
        Integer.class
      )
    );
    mvc
      .perform(
        get(api + "leaves").with(user("alice@example.test").roles("EMPLOYEE"))
      )
      .andExpect(status().isOk())
      .andExpect(
        jsonPath("$.balances[?(@.kind=='Comp')].available").value(
          org.hamcrest.Matchers.contains(480)
        )
      );
    assertEquals(
      200,
      flow(
        "admin",
        "attendance/events",
        Map.of(
          "category",
          "Holiday",
          "day",
          day.toString(),
          "office",
          "",
          "title",
          "Celebration"
        )
      )
    );
    assertEquals(409, flow("alice", "leaves", leave));
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void leaveCarryAndOpeningReserve() throws Exception {
    var now = LocalDate.now();
    var year = now.getYear();
    long emp = db.queryForObject(
      "select id from employees where email='alice@example.test'",
      Long.class
    );
    db.update(
      "update employees set joined=? where id=?",
      now.minusYears(2),
      emp
    );
    db.update(
      "insert into leaves(employee,kind,starts,ends,days,reason,status) values(?,'Earned',?,?,15,'Previous year','Approved')",
      emp,
      LocalDate.of(year - 1, 1, 1),
      LocalDate.of(year - 1, 1, 20)
    );
    assertEquals(
      200,
      flow(
        "admin",
        "leaves/policies",
        Map.of(
          "kind",
          "Earned",
          "effective",
          now.toString(),
          "carry",
          2,
          "allowance",
          18
        )
      )
    );
    db.update(
      "insert into leaves(employee,kind,starts,ends,days,reason) values(?,'Earned',?,?,1,'Opening balance')",
      emp,
      now,
      now
    );
    long id = db.queryForObject(
      "select id from leaves where employee=? and reason='Opening balance'",
      Long.class,
      emp
    );
    mvc
      .perform(
        get(api + "leaves").with(user("alice@example.test").roles("EMPLOYEE"))
      )
      .andExpect(status().isOk())
      .andExpect(
        jsonPath("$.balances[?(@.kind=='Earned')].available").value(
          org.hamcrest.Matchers.contains(19 * 480)
        )
      );
    assertEquals(200, leaveDecision("admin", "ADMIN", id, "reject"));
    mvc
      .perform(
        get(api + "leaves").with(user("alice@example.test").roles("EMPLOYEE"))
      )
      .andExpect(status().isOk())
      .andExpect(
        jsonPath("$.balances[?(@.kind=='Earned')].available").value(
          org.hamcrest.Matchers.contains(20 * 480)
        )
      );
    assertEquals(
      0,
      db.queryForObject(
        "select sum(delta_minutes) from leave_ledger where request_id=?",
        Integer.class,
        id
      )
    );
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void leaveProbationAndWeekend() throws Exception {
    var now = LocalDate.now();
    var friday = LocalDate.of(now.getYear() + 1, 4, 1).with(
      java.time.temporal.TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY)
    );
    var monday = friday.plusDays(3);
    assertEquals(
      200,
      flow(
        "admin",
        "leaves/policies",
        Map.of(
          "kind",
          "Family",
          "effective",
          now.toString(),
          "allowance",
          4,
          "sandwich",
          true,
          "probationAllowed",
          false
        )
      )
    );
    db.update(
      "update employees set probation_end=? where email='alice@example.test'",
      friday
    );
    var request = Map.of(
      "kind",
      "Family",
      "starts",
      friday.toString(),
      "ends",
      monday.toString(),
      "reason",
      "Family visit"
    );
    assertEquals(409, flow("alice", "leaves", request));
    db.update(
      "update employees set probation_end=? where email='alice@example.test'",
      friday.minusDays(1)
    );
    assertEquals(200, flow("alice", "leaves", request));
    assertEquals(
      -4 * 480,
      db.queryForObject(
        "select sum(delta_minutes) from leave_ledger where kind='Family'",
        Integer.class
      )
    );
    assertEquals(
      409,
      flow(
        "alice",
        "leaves",
        Map.of(
          "kind",
          "Family",
          "starts",
          monday.plusDays(1).toString(),
          "ends",
          monday.plusDays(1).toString(),
          "reason",
          "Extra day"
        )
      )
    );
  }

  private Map<String, Object> structure(
    long employee,
    String month,
    int basic
  ) {
    return Map.of(
      "employee",
      employee,
      "effective",
      month,
      "components",
      Map.of(
        "basic",
        basic,
        "housing",
        100,
        "allowances",
        0,
        "employeeContribution",
        0,
        "employerContribution",
        10,
        "overtimeRate",
        30
      )
    );
  }

  private com.fasterxml.jackson.databind.JsonNode quote(
    String month
  ) throws Exception {
    var result = mvc
      .perform(
        post(api + "payroll/preview")
          .with(csrf())
          .with(user("admin@example.test").roles("ADMIN"))
          .contentType("application/json")
          .content(json.writeValueAsBytes(Map.of("period", month)))
      )
      .andExpect(status().isOk())
      .andReturn();
    return json.readTree(result.getResponse().getContentAsString());
  }

  @Test
  void payrollPeriodRace() throws Exception {
    long employee = db.queryForObject(
      "select id from employees where email='alice@example.test'",
      Long.class
    );
    String month = YearMonth.now().plusMonths(10).toString();
    String terms = "payroll/structures",
      changes = "payroll/adjustments",
      save = "payroll/snapshots";
    assertEquals(403, flow("alice", terms, structure(employee, month, 3000)));
    assertEquals(200, flow("admin", terms, structure(employee, month, 3000)));
    var stale = quote(month);
    var key = UUID.randomUUID();
    var change = Map.of(
      "id",
      key,
      "employee",
      employee,
      "period",
      month,
      "category",
      "Arrears",
      "amount",
      50
    );
    for (int i = 0; i < 2; i++) assertEquals(
      200,
      flow("admin", changes, change)
    );
    assertEquals(
      409,
      flow(
        "admin",
        save,
        Map.of(
          "period",
          month,
          "id",
          UUID.randomUUID(),
          "token",
          stale.get("token").asText()
        )
      )
    );
    var current = quote(month);
    assertEquals(3150, current.at("/preview/net").asInt());
    var token = current.get("token").asText();
    try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
      var barrier = new CyclicBarrier(2);
      Callable<Integer> task = () -> {
        barrier.await();
        return flow(
          "admin",
          save,
          Map.of("period", month, "id", UUID.randomUUID(), "token", token)
        );
      };
      var a = pool.submit(task);
      var b = pool.submit(task);
      assertEquals(Set.of(200, 409), Set.of(a.get(), b.get()));
    }
    UUID saved = db.queryForObject(
      "select id from pay_previews where period_start=?",
      UUID.class,
      YearMonth.parse(month).atDay(1)
    );
    assertEquals(
      200,
      flow("admin", save, Map.of("period", month, "id", saved, "token", token))
    );
    assertEquals(409, flow("admin", terms, structure(employee, month, 4000)));
    String next = YearMonth.parse(month).plusMonths(1).toString();
    assertEquals(200, flow("admin", terms, structure(employee, next, 4000)));
    assertEquals(
      200,
      flow("admin", changes + "/" + key + "/reverse", Map.of("period", next))
    );
    assertEquals(
      409,
      flow("admin", changes + "/" + key + "/reverse", Map.of("period", next))
    );
    assertEquals(4050, quote(next).at("/preview/net").asInt());
    mvc
      .perform(
        get(api + save + "/" + saved).with(
          user("admin@example.test").roles("ADMIN")
        )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.net").value(3150.0));
    mvc
      .perform(
        get(api + save + "/" + saved).with(
          user("alice@example.test").roles("EMPLOYEE")
        )
      )
      .andExpect(status().isForbidden());
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void evidenceGate() throws Exception {
    var rule = new HashMap<String, Object>(
      Map.of(
        "code",
        "EXAMPLE",
        "jurisdiction",
        "Test",
        "applicability",
        "Fixture",
        "version",
        "a",
        "source",
        "Sample",
        "exampleReference",
        "A",
        "starts",
        "2026-01-01",
        "ends",
        "2026-01-31",
        "percent",
        "2.5",
        "rounding",
        "HALF_UP"
      )
    );
    rule.put("examples", List.of(Map.of("basis", "101", "expected", "2.52")));
    assertEquals(409, flow("admin", "payroll/rules", rule));
    rule.put("examples", List.of(Map.of("basis", "101", "expected", "2.53")));
    assertEquals(200, flow("admin", "payroll/rules", rule));
    rule.put("version", "b");
    assertEquals(409, flow("admin", "payroll/rules", rule));
    var id = db.queryForObject(
      "select id from pay_rules where code='EXAMPLE'",
      UUID.class
    );
    String path = "payroll/rules/" + id + "/coverage";
    assertEquals(409, flow("admin", path, Map.of("period", "2026-01")));
    var review = Map.of("id", id, "rule", true, "accepted", true);
    assertEquals(409, flow("admin", "payroll/checks", review));
    db.update(
      "insert into employees(name,email,department,title,joined,access_role,password_hash) values('Reviewer','checker@example.test','People','Reviewer',current_date,'HR','!'),('Verifier','verifier@example.test','People','Verifier',current_date,'ADMIN','!')"
    );
    assertEquals(200, flow("checker", "payroll/checks", review));
    assertEquals(409, flow("checker", "payroll/checks", review));
    mvc
      .perform(
        post(api + "payroll/checks")
          .with(csrf())
          .with(user("verifier@example.test").roles("ADMIN"))
          .contentType("application/json")
          .content(json.writeValueAsBytes(review))
      )
      .andExpect(status().isOk());
    mvc
      .perform(
        get(api + "payroll/office").with(
          user("admin@example.test").roles("ADMIN")
        )
      )
      .andExpect(jsonPath("$.liveEnabled").value(false))
      .andExpect(jsonPath("$.checks.length()").value(2));
    assertEquals(200, flow("admin", path, Map.of("period", "2026-01")));
    assertEquals(409, flow("admin", path, Map.of("period", "2026-02")));
  }

  private long person(String actor) {
    return db.queryForObject(
      "select id from employees where email=?",
      Long.class,
      actor + "@example.test"
    );
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void assignedReviews() throws Exception {
    for (String name : List.of("mentor", "colleague", "outsider"))
      db.update(
        "insert into employees(name,email,department,title,joined,access_role,password_hash) values(?,?,'People','Staff',current_date,'HR','!')",
        name,
        name + "@example.test"
      );
    String date = LocalDate.now().toString();
    var cycle = Map.of(
      "title",
      "Growth",
      "cadence",
      "Quarterly",
      "starts",
      date,
      "ends",
      date,
      "scale",
      5,
      "selfWeight",
      20,
      "peerWeight",
      30
    );
    String base = "performance/cycles";
    assertEquals(403, flow("alice", base, cycle));
    assertEquals(200, flow("admin", base, cycle));
    UUID id = db.queryForObject(
      "select id from review_cycles where title='Growth'",
      UUID.class
    );
    String assign = base + "/" + id + "/assign",
      close = base + "/" + id + "/close";
    assertEquals(
      409,
      flow(
        "admin",
        assign,
        Map.of(
          "employee",
          person("alice"),
          "lead",
          person("mentor"),
          "peer",
          person("alice")
        )
      )
    );
    assertEquals(
      200,
      flow(
        "admin",
        assign,
        Map.of(
          "employee",
          person("alice"),
          "lead",
          person("mentor"),
          "peer",
          person("colleague")
        )
      )
    );
    UUID review = db.queryForObject(
      "select id from appraisals where cycle_id=?",
      UUID.class,
      id
    );
    String path = "performance/" + review + "/";
    var goal = Map.of("kind", "KPI", "objective", "Deployments", "target", 4);
    assertEquals(200, flow("alice", path + "goals", goal));
    UUID key = db.queryForObject(
      "select id from review_goals where appraisal=?",
      UUID.class,
      review
    );
    assertEquals(
      200,
      flow("alice", path + "goals/" + key, Map.of("achieved", 3))
    );
    assertEquals(409, flow("admin", close, Map.of()));
    assertEquals(
      409,
      flow(
        "outsider",
        path + "rate",
        Map.of("rating", 5, "remarks", "Not assigned")
      )
    );
    assertEquals(
      409,
      flow("alice", path + "rate", Map.of("rating", 6, "remarks", "Too high"))
    );
    for (var actor : List.of("alice", "mentor", "colleague")) {
      var input = Map.of(
        "rating",
        actor.equals("alice") ? 3 : actor.equals("mentor") ? 4 : 5,
        "remarks",
        actor + " private review"
      );
      assertEquals(200, flow(actor, path + "rate", input));
      assertEquals(409, flow(actor, path + "rate", input));
    }
    assertEquals(
      409,
      flow("alice", path + "goals/" + key, Map.of("achieved", 4))
    );
    mvc
      .perform(
        get(api + "performance").with(
          user("alice@example.test").roles("EMPLOYEE")
        )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.ratings.length()").value(1))
      .andExpect(jsonPath("$.cycles.length()").value(0))
      .andExpect(
        content().string(
          org.hamcrest.Matchers.not(
            org.hamcrest.Matchers.containsString("colleague private")
          )
        )
      );
    var result = Map.of(
      "summary",
      "Successful quarter",
      "recommendation",
      "Development"
    );
    assertEquals(409, flow("admin", path + "publish", result));
    assertEquals(200, flow("admin", close, Map.of()));
    assertEquals(409, flow("mentor", path + "publish", result));
    assertEquals(
      409,
      flow("alice", path + "rate", Map.of("rating", 3, "remarks", "Late"))
    );
    assertEquals(200, flow("admin", path + "publish", result));
    assertEquals(409, flow("admin", path + "publish", result));
    mvc
      .perform(
        get(api + "performance").with(
          user("alice@example.test").roles("EMPLOYEE")
        )
      )
      .andExpect(jsonPath("$.results[0].result").value(4.1));
    mvc
      .perform(
        get(api + "performance").with(user("admin@example.test").roles("ADMIN"))
      )
      .andExpect(jsonPath("$.ratings.length()").value(3));
  }

  @Test
  void learningConcurrency() throws Exception {
    var course = Map.of(
      "id",
      UUID.randomUUID().toString(),
      "title",
      "Foundations",
      "skill",
      "Quality",
      "category",
      "Engineering",
      "lesson",
      "Read the handbook",
      "question",
      "Which document?",
      "solution",
      "Handbook"
    );
    String base = "learning/courses";
    assertEquals(403, flow("alice", base, course));
    for (int i = 0; i < 2; i++) assertEquals(200, flow("admin", base, course));
    var id = db.queryForObject(
      "select id from courses where title='Foundations'",
      UUID.class
    );
    var assign = Map.of(
      "learners",
      List.of(person("alice")),
      "mandatory",
      true,
      "due",
      LocalDate.now().plusDays(1).toString(),
      "expense",
      123
    );
    for (int i = 0; i < 2; i++) assertEquals(
      200,
      flow("admin", base + "/" + id + "/assign", assign)
    );
    var enrollment = db.queryForObject(
      "select id from enrollments where course_id=?",
      UUID.class,
      id
    );
    String path = "learning/" + enrollment + "/";
    assertEquals(409, flow("admin", path + "start", Map.of()));
    assertEquals(
      409,
      flow("alice", path + "complete", Map.of("answer", "Handbook"))
    );
    assertEquals(200, flow("alice", path + "start", Map.of()));
    assertEquals(
      200,
      flow("alice", path + "complete", Map.of("answer", "Book"))
    );
    assertNull(
      db.queryForObject(
        "select certificate from enrollments where id=?",
        UUID.class,
        enrollment
      )
    );
    try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
      var barrier = new CyclicBarrier(2);
      Callable<String> task = () -> {
        barrier.await();
        return mvc
          .perform(
            post(api + path + "complete")
              .with(user("alice@example.test").roles("EMPLOYEE"))
              .with(csrf())
              .contentType("application/json")
              .content("{\"answer\":\"handbook\"}")
          )
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.passed").value(true))
          .andReturn()
          .getResponse()
          .getContentAsString();
      };
      var a = pool.submit(task);
      var b = pool.submit(task);
      assertEquals(a.get(), b.get());
    }
    assertEquals(
      2,
      db.queryForObject(
        "select attempts from enrollments where id=?",
        Integer.class,
        enrollment
      )
    );
    assertEquals(
      1,
      db.queryForObject(
        "select count(*) from notices where event_key=?",
        Integer.class,
        "certificate:" + enrollment
      )
    );
    var revised = new HashMap<>(course);
    revised.put("lesson", "Read the updated handbook");
    assertEquals(409, flow("admin", base, revised));
    revised.put("id", UUID.randomUUID().toString());
    assertEquals(200, flow("admin", base, revised));
    assertEquals(
      2,
      db.queryForObject(
        "select count(*) from courses where title='Foundations'",
        Integer.class
      )
    );
    mvc
      .perform(
        get(api + "learning").with(user("alice@example.test").roles("EMPLOYEE"))
      )
      .andExpect(jsonPath("$.courses.length()").value(1))
      .andExpect(jsonPath("$.courses[0].solution").doesNotExist())
      .andExpect(jsonPath("$.enrollments[0].expense").doesNotExist());
    var feedback = Map.of("stars", 4, "feedback", "Useful");
    assertEquals(200, flow("alice", path + "feedback", feedback));
    assertEquals(409, flow("alice", path + "feedback", feedback));
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void cycleWindowAndVisibility() throws Exception {
    long alice = person("alice"),
      lead = person("admin");
    db.update(
      "insert into employees(name,email,department,title,joined,access_role,password_hash) values('Observer','observer@example.test','People','Staff',current_date,'EMPLOYEE','!')"
    );
    var tomorrow = LocalDate.now().plusDays(1);
    var c = Map.of(
      "title",
      "Window",
      "starts",
      tomorrow.toString(),
      "ends",
      tomorrow.toString(),
      "cadence",
      "Monthly",
      "scale",
      5,
      "selfWeight",
      20
    );
    assertEquals(200, flow("admin", "performance/cycles", c));
    var cycle = db.queryForObject(
      "select id from review_cycles where title='Window'",
      UUID.class
    );
    assertEquals(
      200,
      flow(
        "admin",
        "performance/cycles/" + cycle + "/assign",
        Map.of("employee", alice, "lead", lead)
      )
    );
    var file = db.queryForObject(
      "select id from appraisals where cycle_id=?",
      UUID.class,
      cycle
    );
    var path = "performance/" + file + "/";
    var goal = Map.of(
      "objective",
      "Service uptime",
      "target",
      99,
      "kind",
      "OKR"
    );
    assertEquals(409, flow("alice", path + "goals", goal));
    mvc
      .perform(
        get(api + "performance").with(
          user("observer@example.test").roles("EMPLOYEE")
        )
      )
      .andExpect(jsonPath("$.files.length()").value(0))
      .andExpect(jsonPath("$.goals.length()").value(0));
    db.update(
      "update review_cycles set starts=current_date,ends=current_date where id=?",
      cycle
    );
    assertEquals(200, flow("alice", path + "goals", goal));
    var yesterday = LocalDate.now().minusDays(1);
    db.update(
      "update review_cycles set starts=?,ends=? where id=?",
      yesterday,
      yesterday,
      cycle
    );
    assertEquals(
      409,
      flow("alice", path + "rate", Map.of("rating", 4, "remarks", "Expired"))
    );
    assertEquals(
      200,
      flow("admin", "performance/cycles/" + cycle + "/close", Map.of())
    );
    assertEquals(
      0,
      db.queryForObject(
        "select count(*) from evaluations where appraisal=?",
        Integer.class,
        file
      )
    );
  }

  private void operationsReviewer() {
    db.update(
      "insert into employees(name,email,department,title,joined,access_role,password_hash) values('Reviewer','ops@example.test','People','Staff',current_date,'HR','!')"
    );
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void partialExpense() throws Exception {
    operationsReviewer();
    var type = Map.of("name", "Travel", "limitAmount", 100, "perKm", 2);
    assertEquals(403, flow("alice", "expenses/categories", type));
    assertEquals(200, flow("admin", "expenses/categories", type));
    var cat = db.queryForObject(
      "select id from expense_types where name='Travel'",
      UUID.class
    );
    UUID id = UUID.randomUUID();
    var claim = new HashMap<String, Object>(
      Map.of(
        "id",
        id,
        "category",
        cat,
        "incurred",
        "2025-01-01",
        "purpose",
        "Visit",
        "distance",
        51,
        "center",
        "Sales"
      )
    );
    assertEquals(409, flow("alice", "expenses/claims", claim));
    claim.put("distance", 50);
    claim.put("receipt", UUID.randomUUID());
    assertEquals(403, flow("alice", "expenses/claims", claim));
    claim.remove("receipt");
    claim.put("distance", 50);
    for (int i = 0; i < 2; i++) assertEquals(
      200,
      flow("alice", "expenses/claims", claim)
    );
    String base = "expenses/" + id + "/";
    var review = Map.of("amount", 80, "stage", "Submitted");
    assertEquals(403, flow("alice", base + "review", review));
    assertEquals(200, flow("ops", base + "review", review));
    assertEquals(
      409,
      flow("admin", base + "review", Map.of("stage", "Reviewed", "amount", 81))
    );
    assertEquals(
      200,
      flow("admin", base + "review", Map.of("stage", "Reviewed", "amount", 75))
    );
    var pay = Map.of(
      "amount",
      40,
      "id",
      UUID.randomUUID(),
      "reference",
      "one",
      "previewMonth",
      "2035-05"
    );
    assertEquals(403, flow("ops", base + "payments", pay));
    for (int i = 0; i < 2; i++) assertEquals(
      200,
      flow("admin", base + "payments", pay)
    );
    assertEquals(
      1,
      db.queryForObject(
        "select count(*) from reimbursements r join pay_changes p on p.id=r.preview_change where r.claim_id=? and p.employee=? and p.category='Reimbursement' and p.amount=40 and p.period_start=date '2035-05-01'",
        Integer.class,
        id,
        person("alice")
      )
    );
    assertEquals(
      409,
      flow(
        "admin",
        base + "payments",
        Map.of("amount", 36, "id", UUID.randomUUID(), "reference", "two")
      )
    );
    assertEquals(
      200,
      flow(
        "admin",
        base + "payments",
        Map.of("amount", 35, "id", UUID.randomUUID(), "reference", "two")
      )
    );
    assertEquals(
      "Paid",
      db.queryForObject("select state from claims where id=?", String.class, id)
    );
    assertEquals(
      2,
      db.queryForObject(
        "select count(*) from reimbursements where claim_id=?",
        Integer.class,
        id
      )
    );
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void projectLock() throws Exception {
    operationsReviewer();
    assertEquals(
      200,
      flow("admin", "projects/clients", Map.of("name", "Client A"))
    );
    UUID client = db.queryForObject(
      "select id from clients where name='Client A'",
      UUID.class
    );
    assertEquals(
      200,
      flow(
        "admin",
        "projects/create",
        Map.of("name", "Red", "client", client, "hourly", 60)
      )
    );
    UUID project = db.queryForObject(
      "select id from projects where client=?",
      UUID.class,
      client
    );
    assertEquals(
      200,
      flow(
        "admin",
        "projects/tasks",
        Map.of("project", project, "name", "Test")
      )
    );
    UUID task = db.queryForObject(
      "select id from project_tasks where project=?",
      UUID.class,
      project
    );
    var work = Map.of(
      "task",
      task,
      "worked",
      "2025-01-01",
      "minutes",
      31,
      "description",
      "Work"
    );
    assertEquals(403, flow("alice", "projects/entries", work));
    assertEquals(
      200,
      flow(
        "admin",
        "projects/members",
        Map.of("project", project, "employee", person("alice"))
      )
    );
    assertEquals(200, flow("alice", "projects/entries", work));
    assertEquals(
      409,
      flow(
        "alice",
        "projects/entries",
        Map.of(
          "task",
          task,
          "worked",
          "2025-01-01",
          "minutes",
          1440,
          "description",
          "Extra",
          "billable",
          true
        )
      )
    );
    String path =
      "projects/entries/" +
      db.queryForObject(
        "select id from work_entries where task=?",
        UUID.class,
        task
      );
    assertEquals(
      200,
      flow("alice", path, Map.of("action", "Submit", "revision", 1))
    );
    assertEquals(
      403,
      flow("alice", path, Map.of("action", "Approve", "revision", 2))
    );
    assertEquals(
      200,
      flow(
        "ops",
        path,
        Map.of("action", "Return", "revision", 2, "note", "Check")
      )
    );
    assertEquals(
      200,
      flow(
        "alice",
        path,
        Map.of(
          "action",
          "Correct",
          "revision",
          3,
          "minutes",
          30,
          "note",
          "Done"
        )
      )
    );
    assertEquals(
      200,
      flow("alice", path, Map.of("action", "Submit", "revision", 4))
    );
    assertEquals(
      200,
      flow("ops", path, Map.of("action", "Approve", "revision", 5))
    );
    assertEquals(
      409,
      flow(
        "alice",
        path,
        Map.of(
          "action",
          "Correct",
          "revision",
          6,
          "minutes",
          60,
          "note",
          "Changed"
        )
      )
    );
  }

  @Test
  void exclusiveCustody() throws Exception {
    String tag = UUID.randomUUID().toString().toUpperCase(Locale.ROOT);
    var item = Map.of(
      "name",
      "Notebook",
      "tag",
      tag,
      "condition",
      "Good",
      "category",
      "Laptop"
    );
    assertEquals(403, flow("alice", "assets/register", item));
    assertEquals(200, flow("admin", "assets/register", item));
    UUID asset = db.queryForObject(
      "select id from assets where tag=?",
      UUID.class,
      tag
    );
    String path = "assets/" + asset;
    var gate = new CyclicBarrier(2);
    try (var pool = Executors.newFixedThreadPool(2)) {
      var futures = new ArrayList<Future<Integer>>();
      for (long employee : List.of(person("alice"), person("admin")))
        futures.add(
          pool.submit(() -> {
            gate.await(10, TimeUnit.SECONDS);
            return flow(
              "admin",
              path,
              Map.of(
                "action",
                "Assign",
                "employee",
                employee,
                "condition",
                "Good",
                "revision",
                1
              )
            );
          })
        );
      assertEquals(
        Set.of(200, 409),
        Set.of(futures.get(0).get(), futures.get(1).get())
      );
    }
    String owner =
      db.queryForObject(
        "select holder from assets where id=?",
        Long.class,
        asset
      ) == person("alice")
        ? "alice"
        : "admin";
    var ack = Map.of("action", "Acknowledge", "revision", 2);
    assertEquals(
      403,
      flow(owner.equals("alice") ? "admin" : "alice", path, ack)
    );
    assertEquals(200, flow(owner, path, ack));
    assertEquals(
      200,
      flow(
        "admin",
        path,
        Map.of(
          "action",
          "Transfer",
          "revision",
          3,
          "condition",
          "Good",
          "employee",
          person(owner.equals("alice") ? "admin" : "alice")
        )
      )
    );
    assertEquals(
      409,
      flow(
        "admin",
        path,
        Map.of("action", "Return", "revision", 3, "condition", "Stale")
      )
    );
    assertEquals(
      200,
      flow(
        "admin",
        path,
        Map.of("action", "Return", "revision", 4, "condition", "Good")
      )
    );
    assertEquals(
      5,
      db.queryForObject(
        "select count(*) from asset_events where asset=?",
        Integer.class,
        asset
      )
    );
  }

  private String portal(
    String actor,
    String role,
    String path
  ) throws Exception {
    return mvc
      .perform(get(api + path).with(user(actor + "@example.test").roles(role)))
      .andExpect(status().isOk())
      .andReturn()
      .getResponse()
      .getContentAsString();
  }

  private void portalUser(String actor, String role) {
    db.update(
      "insert into employees(name,email,department,title,joined,access_role,password_hash) values(?,?,'People','Staff',current_date,?,'!')",
      actor,
      actor + "@example.test",
      role
    );
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void portalScope() throws Exception {
    portalUser("boss", "MANAGER");
    db.update(
      "update employees set manager_id=? where id=?",
      person("boss"),
      person("alice")
    );
    assertTrue(portal("boss", "MANAGER", "team").contains("Alice"));
    db.update(
      "update employees set manager_id=null where id=?",
      person("alice")
    );
    assertFalse(portal("boss", "MANAGER", "team").contains("Alice"));
    mvc
      .perform(
        get(api + "team").with(user("alice@example.test").roles("EMPLOYEE"))
      )
      .andExpect(status().isForbidden());
    assertFalse(
      portal(
        "alice",
        "EMPLOYEE",
        "self-service?employee=" + person("admin")
      ).contains("admin@example.test")
    );
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void casePrivacy() throws Exception {
    portalUser("caseworker", "HR");
    portalUser("unassigned", "HR");
    UUID id = UUID.randomUUID();
    String path = "helpdesk/" + id;
    var ticket = Map.of(
      "id",
      id,
      "subject",
      "Confidential detail",
      "message",
      "Private report",
      "category",
      "Grievance",
      "officer",
      person("caseworker"),
      "priority",
      "High"
    );
    for (int i = 0; i < 2; i++) assertEquals(
      200,
      flow("alice", "helpdesk", ticket)
    );
    var note = Map.of(
      "action",
      "Internal",
      "message",
      "Hidden note",
      "revision",
      1,
      "id",
      UUID.randomUUID()
    );
    for (String who : List.of("admin", "unassigned", "alice"))
      assertEquals(403, flow(who, path, note));
    assertEquals(200, flow("caseworker", path, note));
    assertTrue(portal("caseworker", "HR", "helpdesk").contains("Hidden note"));
    assertFalse(
      portal("alice", "EMPLOYEE", "helpdesk").contains("Hidden note")
    );
    assertFalse(
      portal("unassigned", "HR", "helpdesk").contains("Private report")
    );
    assertFalse(
      portal("admin", "ADMIN", "helpdesk").contains("Confidential detail")
    );
    assertEquals(
      200,
      flow(
        "alice",
        path,
        Map.of(
          "action",
          "Escalate",
          "id",
          UUID.randomUUID(),
          "revision",
          1,
          "message",
          "Please follow up"
        )
      )
    );
    assertEquals(
      409,
      flow(
        "caseworker",
        path,
        Map.of(
          "action",
          "Reply",
          "revision",
          1,
          "message",
          "Stale",
          "id",
          UUID.randomUUID()
        )
      )
    );
    assertEquals(
      200,
      flow(
        "caseworker",
        path,
        Map.of(
          "action",
          "Resolve",
          "revision",
          2,
          "message",
          "Resolved",
          "id",
          UUID.randomUUID()
        )
      )
    );
    assertEquals(
      200,
      flow(
        "alice",
        path,
        Map.of(
          "action",
          "Rate",
          "rating",
          5,
          "revision",
          3,
          "id",
          UUID.randomUUID()
        )
      )
    );
    assertEquals(
      409,
      flow(
        "alice",
        path,
        Map.of(
          "action",
          "Rate",
          "rating",
          4,
          "revision",
          4,
          "id",
          UUID.randomUUID()
        )
      )
    );
    db.update(
      "update employees set access_role='EMPLOYEE' where id=?",
      person("caseworker")
    );
    assertFalse(
      portal("caseworker", "EMPLOYEE", "helpdesk").contains("Private report")
    );
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void disclosureThreshold() throws Exception {
    for (String who : List.of("voter1", "voter2", "voter3"))
      portalUser(who, "HR");
    for (int n : List.of(4, 5)) {
      UUID id = UUID.randomUUID();
      var question = Map.of(
        "id",
        id,
        "kind",
        "Survey",
        "question",
        "Pulse " + n
      );
      String path = "community/polls/" + id;
      assertEquals(403, flow("alice", "community/polls", question));
      assertEquals(200, flow("admin", "community/polls", question));
      for (String who : List.of(
        "alice",
        "admin",
        "voter1",
        "voter2",
        "voter3"
      ).subList(0, n))
        assertEquals(
          200,
          flow(who, path + "/vote", Map.of("choice", "Positive"))
        );
      String open = portal("admin", "ADMIN", "community");
      assertFalse(open.contains("positive_count"));
      assertFalse(open.contains("\"results\""));
      assertEquals(403, flow("alice", path + "/close", Map.of()));
      assertEquals(200, flow("admin", path + "/close", Map.of()));
      assertEquals(
        409,
        flow("alice", path + "/vote", Map.of("choice", "Neutral"))
      );
      assertEquals(
        n == 5,
        portal("alice", "EMPLOYEE", "community").contains("\"positive\":5")
      );
    }
  }

  @Test
  void simultaneousVotes() throws Exception {
    UUID id = UUID.randomUUID();
    assertEquals(
      200,
      flow(
        "admin",
        "community/polls",
        Map.of("id", id, "kind", "Poll", "question", "Choose")
      )
    );
    var gate = new CyclicBarrier(2);
    try (var pool = Executors.newFixedThreadPool(2)) {
      Callable<Integer> send = () -> {
        gate.await(10, TimeUnit.SECONDS);
        return flow(
          "alice",
          "community/polls/" + id + "/vote",
          Map.of("choice", "Neutral")
        );
      };
      var a = pool.submit(send);
      var b = pool.submit(send);
      assertEquals(Set.of(200, 409), Set.of(a.get(), b.get()));
    }
    assertEquals(
      1,
      db.queryForObject(
        "select neutral_count from pulse_polls where id=?",
        Integer.class,
        id
      )
    );
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void publishingRules() throws Exception {
    String path = "community/posts";
    var event = new HashMap<String, Object>(
      Map.of(
        "id",
        UUID.randomUUID(),
        "kind",
        "Event",
        "title",
        "Briefing",
        "body",
        "Team meeting",
        "eventDay",
        "2020-01-01"
      )
    );
    assertEquals(403, flow("alice", path, event));
    assertEquals(409, flow("admin", path, event));
    event.put("eventDay", LocalDate.now().plusDays(2).toString());
    assertEquals(200, flow("admin", path, event));
    assertTrue(
      portal("alice", "EMPLOYEE", "self-service").contains("Briefing")
    );
    var guide = Map.of(
      "id",
      UUID.randomUUID(),
      "kind",
      "Guide",
      "title",
      "Handbook",
      "body",
      "Office instructions"
    );
    assertEquals(403, flow("alice", path, guide));
    assertEquals(200, flow("admin", path, guide));
    assertTrue(
      portal("alice", "EMPLOYEE", "community").contains("Office instructions")
    );
    assertEquals(
      403,
      flow(
        "alice",
        path,
        Map.of(
          "id",
          UUID.randomUUID(),
          "kind",
          "Recognition",
          "title",
          "Self",
          "body",
          "Thanks",
          "recipient",
          person("alice")
        )
      )
    );
    var ticket = new HashMap<String, Object>(
      Map.of(
        "id",
        UUID.randomUUID(),
        "officer",
        person("admin"),
        "category",
        "General",
        "priority",
        "Normal",
        "subject",
        "Question",
        "message",
        "Help"
      )
    );
    assertEquals(403, flow("alice", "helpdesk", ticket));
    portalUser("docsagent", "HR");
    ticket.put("officer", person("docsagent"));
    ticket.put("attachment", UUID.randomUUID());
    assertEquals(403, flow("alice", "helpdesk", ticket));
  }

  @Test
  void competingResolutions() throws Exception {
    String agent = "officer" + UUID.randomUUID().toString().substring(0, 8);
    portalUser(agent, "HR");
    try {
      UUID id = UUID.randomUUID();
      assertEquals(
        200,
        flow(
          "alice",
          "helpdesk",
          Map.of(
            "id",
            id,
            "officer",
            person(agent),
            "category",
            "Documents",
            "priority",
            "Normal",
            "subject",
            "Letter",
            "message",
            "Employment letter"
          )
        )
      );
      var gate = new CyclicBarrier(2);
      try (var pool = Executors.newFixedThreadPool(2)) {
        Callable<Integer> resolve = () -> {
          gate.await(10, TimeUnit.SECONDS);
          return flow(
            agent,
            "helpdesk/" + id,
            Map.of(
              "id",
              UUID.randomUUID(),
              "action",
              "Resolve",
              "revision",
              1,
              "message",
              "Letter sent"
            )
          );
        };
        var a = pool.submit(resolve);
        var b = pool.submit(resolve);
        assertEquals(Set.of(200, 409), Set.of(a.get(), b.get()));
      }
      assertEquals(
        1,
        db.queryForObject(
          "select count(*) from case_messages where ticket=? and kind='Resolve'",
          Integer.class,
          id
        )
      );
    } finally {
      db.update("update employees set active=false where id=?", person(agent));
    }
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void exitCutoff() throws Exception {
    String day = LocalDate.now().plusDays(2).toString();
    var request = Map.of("lastDay", day, "reason", "Moving");
    assertEquals(200, flow("alice", "exits", request));
    assertEquals(409, flow("alice", "exits", request));
    UUID id = db.queryForObject(
      "select id from departures where employee=?",
      UUID.class,
      person("alice")
    );
    String path = "exits/" + id;
    var schedule = Map.of("action", "Schedule", "lastDay", day);
    assertEquals(403, flow("alice", path, schedule));
    assertEquals(200, flow("admin", path, schedule));
    assertEquals(409, flow("admin", path, schedule));
    assertEquals(409, flow("admin", path, Map.of("action", "Department")));
    assertEquals(
      200,
      flow("alice", path, Map.of("action", "Handover", "note", "Finished"))
    );
    assertEquals(200, flow("admin", path, Map.of("action", "Department")));
    assertEquals(
      200,
      flow(
        "admin",
        path,
        Map.of("action", "Finance", "settlement", 200, "encashment", 50)
      )
    );
    var archive = Map.of("action", "Archive", "rehire", true);
    assertEquals(409, flow("admin", path, archive));
    db.update("update departures set cutoff=current_timestamp where id=?", id);
    mvc
      .perform(
        get(api + "workspace").with(
          user("alice@example.test").roles("EMPLOYEE")
        )
      )
      .andExpect(status().isForbidden());
    UUID asset = UUID.randomUUID();
    db.update(
      "insert into assets(id,tag,category,name,condition_note,state,holder) values(?,'CLEARANCE','Laptop','Device','New','Issued',?)",
      asset,
      person("alice")
    );
    assertEquals(409, flow("admin", path, archive));
    assertEquals(
      200,
      flow(
        "admin",
        "assets/" + asset,
        Map.of("revision", 1, "action", "Return", "condition", "Good")
      )
    );
    assertEquals(200, flow("admin", path, archive));
    assertEquals(409, flow("admin", path, archive));
  }

  private Map<String, Object> benefit(String name, String eligibility) {
    var day = LocalDate.now();
    return Map.of(
      "title",
      name,
      "eligibility",
      eligibility,
      "opens",
      day.minusDays(2).toString(),
      "closes",
      day.plusDays(2).toString(),
      "starts",
      day.plusDays(3).toString(),
      "ends",
      day.plusYears(1).toString(),
      "monthly",
      90
    );
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void restrictedPlanning() throws Exception {
    portalUser("planner", "HR");
    var plan = benefit("Coverage", "Intern");
    assertEquals(403, flow("alice", "benefits", plan));
    assertEquals(200, flow("admin", "benefits", plan));
    UUID id = db.queryForObject(
      "select id from benefit_plans where title='Coverage'",
      UUID.class
    );
    String path = "benefits/" + id + "/enroll";
    assertEquals(409, flow("alice", path, Map.of("dependents", 1)));
    db.update(
      "update benefit_plans set eligibility='All',opens=closes where id=?",
      id
    );
    assertEquals(409, flow("alice", path, Map.of("dependents", 1)));
    assertEquals(
      200,
      flow(
        "planner",
        "planning",
        Map.of(
          "department",
          "People",
          "title",
          "Designer",
          "horizon",
          LocalDate.now().plusYears(1).toString(),
          "critical",
          true,
          "seats",
          2,
          "budget",
          3000
        )
      )
    );
    UUID target = db.queryForObject(
      "select id from staffing_targets where title='Designer'",
      UUID.class
    );
    var body = Map.of(
      "candidate",
      person("planner"),
      "readiness",
      "Developing"
    );
    String nominate = "planning/" + target + "/succession";
    assertEquals(403, flow("planner", nominate, body));
    assertEquals(200, flow("admin", nominate, body));
    assertTrue(portal("admin", "ADMIN", "planning").contains("Developing"));
    assertFalse(portal("planner", "HR", "planning").contains("Developing"));
    portalUser("coadmin", "ADMIN");
    assertFalse(portal("coadmin", "ADMIN", "planning").contains("Developing"));
    mvc
      .perform(
        get(api + "planning").with(user("alice@example.test").roles("EMPLOYEE"))
      )
      .andExpect(status().isForbidden());
  }

  @Test
  void enrollmentRace() throws Exception {
    String name = UUID.randomUUID().toString();
    assertEquals(200, flow("admin", "benefits", benefit(name, "All")));
    UUID id = db.queryForObject(
      "select id from benefit_plans where title=?",
      UUID.class,
      name
    );
    var gate = new CyclicBarrier(2);
    try (var pool = Executors.newFixedThreadPool(2)) {
      Callable<Integer> enroll = () -> {
        gate.await(10, TimeUnit.SECONDS);
        return flow(
          "alice",
          "benefits/" + id + "/enroll",
          Map.of("dependents", 2)
        );
      };
      var a = pool.submit(enroll);
      var b = pool.submit(enroll);
      assertEquals(Set.of(200, 409), Set.of(a.get(), b.get()));
    }
    assertEquals(
      1,
      db.queryForObject(
        "select count(*) from benefit_choices where plan_id=?",
        Integer.class,
        id
      )
    );
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void lateHandover() throws Exception {
    String day = LocalDate.now().plusDays(1).toString();
    assertEquals(
      200,
      flow("alice", "exits", Map.of("lastDay", day, "reason", "Moving"))
    );
    UUID id = db.queryForObject(
      "select id from departures where employee=?",
      UUID.class,
      person("alice")
    );
    String path = "exits/" + id;
    assertEquals(
      200,
      flow("admin", path, Map.of("action", "Schedule", "lastDay", day))
    );
    var note = Map.of("action", "VerifyHandover", "note", "Received");
    assertEquals(409, flow("admin", path, note));
    db.update("update departures set cutoff=current_timestamp where id=?", id);
    assertEquals(200, flow("admin", path, note));
    assertEquals(409, flow("admin", path, note));
  }

  private Map<String, String> reportPeriod() {
    return Map.of(
      "start",
      LocalDate.now().minusDays(14).toString(),
      "end",
      LocalDate.now().minusDays(1).toString()
    );
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void analyticsScope() throws Exception {
    portalUser("analyst", "HR");
    portalUser("second", "ADMIN");
    assertEquals(403, flow("alice", "analytics", reportPeriod()));
    assertEquals(
      409,
      flow(
        "admin",
        "analytics",
        Map.of("start", "2020-01-01", "end", "2025-01-01")
      )
    );
    assertEquals(200, flow("analyst", "analytics", reportPeriod()));
    UUID hr = db.queryForObject(
      "select id from report_snapshots where owner_id=?",
      UUID.class,
      person("analyst")
    );
    assertFalse(portal("analyst", "HR", "analytics/" + hr).contains("Payroll"));
    assertEquals(
      403,
      flow("analyst", "analytics/" + hr + "/download", Map.of("format", "CSV"))
    );
    var query = new HashMap<>(reportPeriod());
    query.put("department", "People");
    assertEquals(200, flow("admin", "analytics", query));
    UUID id = db.queryForObject(
      "select id from report_snapshots where owner_id=? and department='People' order by created desc limit 1",
      UUID.class,
      person("admin")
    );
    String path = "analytics/" + id;
    String json = portal("admin", "ADMIN", path);
    assertTrue(json.contains("Payroll"));
    var report = new com.fasterxml.jackson.databind.ObjectMapper().readTree(
      json
    );
    int expected = db.queryForObject(
      "select count(*) from employees where active and department='People' and joined<=?",
      Integer.class,
      LocalDate.parse(query.get("end"))
    );
    assertEquals(expected, report.path("lines").get(0).path("value").asInt());
    db.update(
      "update employees set joined=? where id=?",
      LocalDate.now().minusYears(2),
      person("analyst")
    );
    assertEquals(json, portal("admin", "ADMIN", path));
    mvc
      .perform(get(api + path).with(user("second@example.test").roles("ADMIN")))
      .andExpect(status().isForbidden());
    byte[] bytes = mvc
      .perform(
        post(api + path + "/download")
          .with(csrf())
          .with(user("admin@example.test").roles("ADMIN"))
          .contentType("application/json")
          .content("{\"format\":\"CSV\"}")
      )
      .andExpect(status().isOk())
      .andReturn()
      .getResponse()
      .getContentAsByteArray();
    String csv = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
    assertEquals(report.path("lines").size() + 1, csv.lines().count());
    assertTrue(csv.contains("\"Closing headcount\",\"\",\"" + expected + "\""));
    db.update(
      "update employees set access_role='HR' where id=?",
      person("admin")
    );
    mvc
      .perform(
        post(api + path + "/download")
          .with(csrf())
          .with(user("admin@example.test").roles("HR"))
          .contentType("application/json")
          .content("{\"format\":\"CSV\"}")
      )
      .andExpect(status().isForbidden());
  }

  @Autowired
  com.peoplecore.analytics.ReportWorker reportWorker;

  @Test
  void reportDelivery() throws Exception {
    portalUser("subscriber", "ADMIN");
    long owner = person("subscriber");
    db.update(
      "insert into report_subscriptions(id,owner_id,due,enabled) values(?,?,?,true)",
      UUID.randomUUID(),
      owner,
      LocalDate.now().minusDays(2)
    );
    var gate = new CyclicBarrier(2);
    try (var pool = Executors.newFixedThreadPool(2)) {
      Callable<Boolean> task = () -> {
        gate.await(10, TimeUnit.SECONDS);
        reportWorker.tick();
        return true;
      };
      var one = pool.submit(task);
      var two = pool.submit(task);
      one.get();
      two.get();
    }
    assertEquals(
      1,
      db.queryForObject(
        "select count(*) from report_snapshots where owner_id=? and delivery_day is not null",
        Integer.class,
        owner
      )
    );
    db.update(
      "update report_snapshots set created=current_timestamp-interval '10' day, expires=current_timestamp-interval '1' day where owner_id=?",
      owner
    );
    reportWorker.tick();
    assertEquals(
      0,
      db.queryForObject(
        "select count(*) from report_snapshots where owner_id=?",
        Integer.class,
        owner
      )
    );
    db.update("update employees set active=false where id=?", owner);
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void datedAnalytics() throws Exception {
    portalUser("rostered", "EMPLOYEE");
    long employee = person("rostered");
    var day = LocalDate.now().minusDays(7);
    db.update(
      "update employees set office='=1+2',joined=? where id=?",
      day.minusDays(2),
      employee
    );
    for (int i = 0; i < 3; i++) {
      var work = day.plusDays(i == 2 ? 1 : 0);
      var start = work.atTime(9, 0).atOffset(ZoneOffset.UTC);
      db.update(
        "insert into roster(id,employee,work_day,revision,zone,starts,ends,grace,break_min,flexible) values(?,?,?,?,'UTC',?,?,0,0,false)",
        UUID.randomUUID(),
        employee,
        work,
        i + 1,
        start,
        start.plusHours(8)
      );
    }
    db.update(
      "insert into attendance(employee,work_day,arrival,departure,extra_min) values(?,?,?,?,?)",
      employee,
      day,
      day.atTime(9, 0),
      day.atTime(18, 0),
      60
    );
    assertEquals(
      200,
      flow(
        "admin",
        "analytics",
        Map.of(
          "office",
          "=1+2",
          "start",
          day.toString(),
          "end",
          day.plusDays(1).toString()
        )
      )
    );
    UUID id = db.queryForObject(
      "select id from report_snapshots where office='=1+2'",
      UUID.class
    );
    var json = new com.fasterxml.jackson.databind.ObjectMapper().readTree(
      portal("admin", "ADMIN", "analytics/" + id)
    );
    var metrics = new HashMap<String, Integer>();
    json
      .path("lines")
      .forEach(line ->
        metrics.put(line.path("metric").asText(), line.path("value").asInt())
      );
    assertEquals(1, metrics.get("Closing headcount"));
    assertEquals(2, metrics.get("Rostered days"));
    assertEquals(50, metrics.get("Attendance"));
    assertEquals(1, metrics.get("Missing attendance"));
    assertEquals(60, metrics.get("Overtime"));
    assertFalse(metrics.containsKey("Offer acceptance"));
    var response = mvc
      .perform(
        post(api + "analytics/" + id + "/download")
          .with(csrf())
          .with(user("admin@example.test").roles("ADMIN"))
          .contentType("application/json")
          .content("{\"format\":\"CSV\"}")
      )
      .andExpect(status().isOk())
      .andReturn()
      .getResponse();
    assertTrue(response.getContentAsString().contains("\"'=1+2\""));
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void subscriptionLifecycle() throws Exception {
    String base = "subscription/";
    assertEquals(403, flow("alice", base + "trial", Map.of()));
    assertEquals(200, flow("admin", base + "trial", Map.of()));
    assertEquals(409, flow("admin", base + "trial", Map.of()));
    assertEquals(
      200,
      flow("admin", base + "features", Map.of("enabled", false, "revision", 1))
    );
    assertEquals(
      409,
      flow("admin", "analytics/schedule", Map.of("enabled", true))
    );
    db.update(
      "update subscriptions set valid_until=?,grace_until=?",
      LocalDate.now().minusDays(4),
      LocalDate.now().plusDays(3)
    );
    assertTrue(portal("admin", "ADMIN", "subscription").contains("Grace"));
    assertEquals(200, flow("admin", "analytics", reportPeriod()));
    db.update(
      "update subscriptions set valid_until=?,grace_until=?",
      LocalDate.now().minusDays(12),
      LocalDate.now().minusDays(5)
    );
    assertEquals(409, flow("admin", "analytics", reportPeriod()));
    assertTrue(portal("alice", "EMPLOYEE", "workspace").contains("Alice"));
    var hire = Map.of(
      "name",
      "Staff",
      "email",
      "staff15@example.test",
      "password",
      UUID.randomUUID().toString(),
      "joined",
      "2025-01-01",
      "title",
      "Staff",
      "department",
      "People",
      "access_role",
      "EMPLOYEE"
    );
    assertEquals(409, flow("admin", "employees", hire));
    UUID first = UUID.randomUUID();
    var quote = Map.of("tier", "Core", "id", first);
    for (int i = 0; i < 2; i++) assertEquals(
      200,
      flow("admin", base + "invoices", quote)
    );
    var firstAmount = db.queryForObject(
      "select amount from billing_invoices where id=?",
      BigDecimal.class,
      first
    );
    portalUser("seatchange", "EMPLOYEE");
    String path = base + "invoices/" + first;
    assertEquals(
      409,
      flow(
        "admin",
        path + "/payments",
        Map.of(
          "eventId",
          UUID.randomUUID(),
          "amount",
          firstAmount,
          "currency",
          "USD"
        )
      )
    );
    assertEquals(200, flow("admin", path + "/void", Map.of()));
    UUID second = UUID.randomUUID();
    assertEquals(
      200,
      flow("admin", base + "invoices", Map.of("tier", "Core", "id", second))
    );
    String pay = base + "invoices/" + second + "/payments";
    var event = Map.of(
      "eventId",
      UUID.randomUUID(),
      "amount",
      firstAmount.add(new BigDecimal("5.00")),
      "currency",
      "USD"
    );
    assertEquals(403, flow("alice", pay, event));
    assertEquals(
      409,
      flow(
        "admin",
        pay,
        Map.of(
          "eventId",
          UUID.randomUUID(),
          "amount",
          firstAmount,
          "currency",
          "USD"
        )
      )
    );
    for (int i = 0; i < 2; i++) assertEquals(200, flow("admin", pay, event));
    assertEquals(
      1,
      db.queryForObject("select count(*) from billing_events", Integer.class)
    );
    assertEquals(200, flow("admin", "employees", hire));
    assertEquals(
      409,
      flow("admin", "analytics/schedule", Map.of("enabled", true))
    );
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void restrictedSupport() throws Exception {
    portalUser("agent15", "HR");
    String path = "subscription/support";
    for (String action : List.of("expired", "revoke", "resolve")) {
      UUID id = UUID.randomUUID();
      var grant = Map.of(
        "id",
        id,
        "recipient",
        person("alice"),
        "subject",
        "Capacity",
        "purpose",
        "Review seat totals",
        "minutes",
        15
      );
      assertEquals(403, flow("agent15", path, grant));
      assertEquals(200, flow("admin", path, grant));
      String base = path + "/" + id + "/";
      assertEquals(403, flow("agent15", base + "usage", Map.of()));
      assertEquals(200, flow("alice", base + "usage", Map.of()));
      assertEquals(
        1,
        db.queryForObject(
          "select count(*) from support_reads where request_id=?",
          Integer.class,
          id
        )
      );
      if (action.equals("expired")) db.update(
        "update support_requests set expires=current_timestamp where id=?",
        id
      );
      else if (action.equals("revoke")) assertEquals(
        200,
        flow("admin", base + action, Map.of())
      );
      else assertEquals(
        200,
        flow("alice", base + action, Map.of("note", "Reviewed"))
      );
      assertEquals(403, flow("alice", base + "usage", Map.of()));
      assertFalse(
        portal("alice", "EMPLOYEE", "subscription").contains("Capacity")
      );
    }
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void scopedStatus() throws Exception {
    var base = "integrations";
    var body = Map.of("label", "Local monitor", "days", 2);
    assertEquals(403, flow("alice", base + "/keys", body));
    assertEquals(
      409,
      flow("admin", base + "/probes", Map.of("id", UUID.randomUUID()))
    );
    for (String action : List.of("revoke", "expire", "demote")) {
      var result = mvc
        .perform(
          post(api + base + "/keys")
            .with(user("admin@example.test").roles("ADMIN"))
            .with(csrf())
            .contentType("application/json")
            .content(
              new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsBytes(
                body
              )
            )
        )
        .andExpect(status().isOk())
        .andExpect(header().string("Cache-Control", "no-store"))
        .andReturn();
      var parsed = new com.fasterxml.jackson.databind.ObjectMapper().readTree(
        result.getResponse().getContentAsString()
      );
      var id = UUID.fromString(parsed.path("id").asText());
      var key = parsed.path("secret").asText();
      assertFalse(portal("admin", "ADMIN", base).contains(key));
      assertNotEquals(
        key,
        db.queryForObject(
          "select digest from status_keys where id=?",
          String.class,
          id
        )
      );
      mvc
        .perform(
          get(api + base + "/status")
            .header("X-Company", "local")
            .header("X-Status-Key", key)
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.configured").value(false))
        .andExpect(jsonPath("$.keys").doesNotExist());
      mvc
        .perform(
          get(api + "workspace")
            .header("X-Company", "local")
            .header("X-Status-Key", key)
        )
        .andExpect(status().isUnauthorized());
      if (action.equals("revoke")) assertEquals(
        200,
        flow("admin", base + "/keys/" + id + "/revoke", Map.of())
      );
      else if (action.equals("expire")) db.update(
        "update status_keys set expires=current_timestamp where id=?",
        id
      );
      else db.update(
        "update employees set access_role='HR' where id=?",
        person("admin")
      );
      mvc
        .perform(
          get(api + base + "/status")
            .header("X-Company", "local")
            .header("X-Status-Key", key)
        )
        .andExpect(status().isUnauthorized());
    }
  }
}
