package com.peoplecore.recruiting;

import static com.peoplecore.identity.Access.require;

import com.peoplecore.identity.Access;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@Transactional
class Recruitment {

  static final String HIRING = "hasAnyRole('ADMIN','HR','RECRUITER')";
  final Access a;
  final JdbcTemplate db;

  Recruitment(Access a, JdbcTemplate db) {
    this.a = a;
    this.db = db;
  }

  @GetMapping("/careers")
  List<Map<String, Object>> openings(
    @RequestParam(required = false) String company
  ) {
    a.publicCompany(company);
    return db.queryForList(
      "select id,title,department,location,status from jobs where status='Open' order by id desc"
    );
  }

  record Job(
    @NotBlank @Size(max = 100) String title,
    @NotBlank String department,
    @NotBlank @Size(max = 100) String location
  ) {}

  @PostMapping("/jobs")
  @PreAuthorize(HIRING)
  void publish(@Valid @RequestBody Job j) {
    a.log("Published " + j.title);
    db.update(
      "insert into jobs(title,department,location) values(?,?,?)",
      j.title,
      j.department,
      j.location
    );
  }

  @PostMapping("/jobs/{id}/close")
  @PreAuthorize(HIRING)
  void close(@PathVariable long id) {
    a.log("Closed job #" + id);
    require(
      db.update("update jobs set status='Closed' where id=?", id) == 1,
      "Job unavailable"
    );
  }

  record Applicant(
    @Positive long job,
    @NotBlank @Size(max = 100) String name,
    @Email @NotBlank @Size(max = 150) String email
  ) {}

  @PostMapping("/careers")
  void apply(
    @Valid @RequestBody Applicant c,
    @RequestParam(required = false) String company
  ) {
    a.publicCompany(company);
    require(
      db.update(
        "insert into applications(job,name,email) select id,?,? from jobs where id=? and status='Open'",
        c.name,
        c.email.toLowerCase(Locale.ROOT),
        c.job
      ) == 1,
      "Position closed"
    );
  }

  record Move(@NotBlank String stage, LocalDateTime interview) {}

  static final List<String> stages = List.of(
    "Applied",
    "Under Review",
    "Shortlisted",
    "Interview",
    "Selected",
    "Offer Accepted",
    "Onboarding"
  );

  @PatchMapping("/applications/{id}/status")
  @PreAuthorize(HIRING)
  void advance(@PathVariable long id, @Valid @RequestBody Move m) {
    a.log("Application #" + id + " → " + m.stage);
    var current = db.queryForList(
      "select stage from applications where id=? for update",
      String.class,
      id
    );
    require(!current.isEmpty(), "Unknown application");
    int i = stages.indexOf(current.getFirst());
    require(
      i >= 0 &&
        (m.stage.equals("Rejected") ||
          m.stage.equals("Withdrawn") ||
          (i == 3 && m.stage.equals("Interview")) ||
          (i + 1 < stages.size() && stages.get(i + 1).equals(m.stage))),
      "Invalid stage change"
    );
    if (m.stage.equals("Interview")) require(
      m.interview != null && m.interview.isAfter(LocalDateTime.now()),
      "Choose a future interview"
    );
    db.update(
      "update applications set stage=?,interview=? where id=?",
      m.stage,
      m.stage.equals("Interview") ? m.interview : null,
      id
    );
  }
}
