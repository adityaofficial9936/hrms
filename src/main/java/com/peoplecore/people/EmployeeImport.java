package com.peoplecore.people;

import static org.springframework.http.HttpStatus.*;

import com.peoplecore.identity.Access;
import com.peoplecore.organization.Organization;
import jakarta.validation.*;
import jakarta.validation.constraints.*;
import java.io.*;
import java.time.*;
import java.util.*;
import org.apache.commons.csv.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/employees/import")
@PreAuthorize("hasAnyRole('ADMIN','HR')")
class EmployeeImport {

  record Upload(@NotBlank @Size(max = 250000) String csv) {}

  private final ImportService service;

  EmployeeImport(ImportService service) {
    this.service = service;
  }

  @PostMapping
  ImportService.Result upload(@Valid @RequestBody Upload input) {
    return service.process(input.csv);
  }
}

@org.springframework.stereotype.Service
class ImportService {

  private final Access access;
  private final Organization org;
  private final Employment employment;
  private final JdbcTemplate db;
  private final Validator validator;

  private final com.peoplecore.platform.Entitlements limits;

  ImportService(
    com.peoplecore.platform.Entitlements limits,
    Access access,
    Organization org,
    Employment employment,
    JdbcTemplate db,
    Validator validator
  ) {
    this.limits = limits;
    this.access = access;
    this.org = org;
    this.employment = employment;
    this.db = db;
    this.validator = validator;
  }

  record Result(int created, int skipped) {}

  record Row(
    @NotBlank @Size(max = 100) String name,
    @NotBlank @Email @Size(max = 150) String email,
    @NotBlank @Size(max = 80) String department,
    @NotBlank @Size(max = 100) String title,
    LocalDate joined
  ) {}

  private ResponseStatusException invalid(long n, String reason) {
    return new ResponseStatusException(
      BAD_REQUEST,
      "CSV record " + n + " · " + reason + ". No changes saved."
    );
  }

  @Transactional
  public Result process(String input) {
    access.id();
    org.lock();
    String prefix = org.settings().prefix();
    Set<String> departments = new HashSet<>(
      db.queryForList("select name from departments", String.class)
    );
    int added = 0,
      skipped = 0;
    try (
      var parser = CSVParser.parse(
        input.replaceFirst("^\\uFEFF", ""),
        CSVFormat.DEFAULT
      )
    ) {
      for (var line : parser) {
        long n = line.getRecordNumber();
        if (n == 1) {
          if (
            !line
              .toList()
              .equals(List.of("name", "email", "department", "title", "joined"))
          ) throw invalid(n, "Expected name,email,department,title,joined");
          continue;
        }
        if (n > 501 || line.size() != 5) throw invalid(
          n,
          "Expected five columns and at most 500 employees"
        );
        LocalDate joined;
        try {
          joined = LocalDate.parse(line.get(4).trim());
        } catch (DateTimeException e) {
          throw invalid(n, "Use YYYY-MM-DD for joined");
        }
        var row = new Row(
          line.get(0).trim(),
          line.get(1).trim().toLowerCase(Locale.ROOT),
          line.get(2).trim(),
          line.get(3).trim(),
          joined
        );
        if (
          !validator.validate(row).isEmpty() ||
          !departments.contains(row.department)
        ) throw invalid(n, "Check required fields, work email and department");
        var matches = db.query(
          "select name,department,title,joined,active,access_role from employees where email=?",
          (rs, i) ->
            row.name.equals(rs.getString(1)) &&
            row.department.equals(rs.getString(2)) &&
            row.title.equals(rs.getString(3)) &&
            row.joined.equals(rs.getObject(4, LocalDate.class)) &&
            rs.getBoolean(5) &&
            rs.getString(6).equals("EMPLOYEE"),
          row.email
        );
        if (!matches.isEmpty()) {
          if (!matches.getFirst()) throw invalid(
            n,
            "Email already assigned to a different record"
          );
          skipped++;
          continue;
        }
        limits.employee();
        db.update(
          "insert into employees(name,email,department,title,joined,access_role,password_hash) values(?,?,?,?,?,'EMPLOYEE','!')",
          row.name,
          row.email,
          row.department,
          row.title,
          row.joined
        );
        employment.register(row.email, prefix);
        added++;
      }
    } catch (IOException | UncheckedIOException e) {
      throw new ResponseStatusException(
        BAD_REQUEST,
        "Malformed CSV. No changes saved."
      );
    }
    if (added + skipped == 0) throw invalid(2, "Missing employee records");
    access.log("Imported " + added + " employees, skipped " + skipped);
    return new Result(added, skipped);
  }
}
