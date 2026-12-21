package com.peoplecore;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.time.*;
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
    long job = db.queryForObject("select id from jobs", Long.class);
    String form = """
    {"job":%d,"name":"Test Hire","email":"new@example.test"}
    """.formatted(job);
    mvc
      .perform(
        post(api + "careers")
          .with(csrf())
          .contentType("application/json")
          .content(form)
      )
      .andExpect(status().isOk());
    long id = db.queryForObject("select id from applications", Long.class);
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
    mvc
      .perform(
        post(api + "employees")
          .with(admin)
          .with(csrf())
          .contentType("application/json")
          .content(hire)
      )
      .andExpect(status().isOk());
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
}
