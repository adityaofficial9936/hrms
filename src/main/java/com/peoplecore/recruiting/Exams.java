package com.peoplecore.recruiting;

import static com.peoplecore.identity.Access.require;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.peoplecore.identity.Access;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class Exams {

  final Access access;
  final JdbcTemplate db;
  final ObjectMapper mapper;

  Exams(Access access, JdbcTemplate db, ObjectMapper mapper) {
    this.access = access;
    this.db = db;
    this.mapper = mapper;
  }

  record Question(
    @NotBlank @Size(max = 80) String section,
    @NotNull @Pattern(regexp = "MCQ|Aptitude|Written|Coding") String kind,
    @NotBlank @Size(max = 1000) String prompt,
    @NotNull @Size(max = 6) List<@NotBlank @Size(max = 250) String> options,
    Integer correct
  ) {
    boolean objective() {
      return kind.equals("MCQ") || kind.equals("Aptitude");
    }
  }

  record Assessment(
    @NotBlank @Size(max = 100) String title,
    @Min(1) @Max(240) int minutes,
    @Min(1) @Max(100) int pass_percent,
    @Min(0) @Max(100) int penalty,
    @NotEmpty @Size(max = 40) List<@NotNull @Valid Question> questions
  ) {}

  record Invite(
    @NotNull UUID assessment,
    @Positive long evaluator,
    @Min(1) @Max(90) int days
  ) {}

  record Grade(
    @NotNull UUID test,
    @NotNull @Min(0) @Max(4000) Integer points,
    @NotBlank @Size(max = 1000) String review
  ) {}

  private String json(Object value) {
    try {
      return mapper.writeValueAsString(value);
    } catch (java.io.IOException ex) {
      throw new IllegalStateException(ex);
    }
  }

  private <T> T read(Object value, Class<T> type) {
    try {
      return mapper.readValue((String) value, type);
    } catch (java.io.IOException ex) {
      throw new IllegalStateException(ex);
    }
  }

  UUID create(Assessment a) {
    long actor = access.id();
    for (var q : a.questions) {
      if (q.objective()) require(
        q.options.size() >= 2 &&
          new HashSet<>(q.options).size() == q.options.size() &&
          q.correct != null &&
          q.correct >= 0 &&
          q.correct < q.options.size(),
        "Provide distinct choices and one correct answer"
      );
      else require(
        q.options.isEmpty() && q.correct == null,
        "Written answers require manual evaluation"
      );
    }
    UUID id = UUID.randomUUID();
    db.update(
      "insert into assessment_bank(id,title,minutes,pass_percent,penalty,questions,author) values(?,?,?,?,?,?,?)",
      id,
      a.title,
      a.minutes,
      a.pass_percent,
      a.penalty,
      json(a.questions),
      actor
    );
    access.log("Published assessment " + id);
    return id;
  }

  void invite(long id, Invite input) {
    long me = access.id();
    require(
      !db
        .queryForList(
          "select a.id from applications a join jobs j on j.id=a.job join employees e on e.id=? and e.active where a.id=? and a.portal_hash is not null and a.valid_until>current_timestamp and a.stage in ('Applied','Under Review','Shortlisted','Interview') and (e.access_role in ('ADMIN','HR') or (e.access_role='RECRUITER' and e.id=j.recruiter))",
          input.evaluator,
          id
        )
        .isEmpty(),
      "Select a portal applicant and an eligible hiring reviewer"
    );
    require(
      db.update(
        "insert into test_attempts(id,applicant,assessment,evaluator,expires) select ?,?,id,?,? from assessment_bank where id=?",
        UUID.randomUUID(),
        id,
        input.evaluator,
        OffsetDateTime.now().plusDays(input.days),
        input.assessment
      ) == 1,
      "Assessment unavailable"
    );
    db.update(
      "insert into hiring_events(applicant,actor,kind,detail) values(?,?,'Assessment invited',?)",
      id,
      me,
      input.assessment.toString()
    );
    access.log("Invited applicant #" + id);
  }

  // The caller locks the application before every attempt mutation. Shared bank entries are immutable.
  private static final String QUERY = """
  select t.*,b.questions,b.title,b.minutes,b.pass_percent,b.penalty from test_attempts t join assessment_bank b on b.id=t.assessment where t.applicant=?
  """;

  private OffsetDateTime instant(Object value) {
    if (value instanceof java.sql.Timestamp time) return time
      .toInstant()
      .atOffset(ZoneOffset.UTC);
    return (OffsetDateTime) value;
  }

  private int percent(int auto, int manual, int count) {
    return BigDecimal.valueOf(Math.max(0, auto + manual))
      .divide(BigDecimal.valueOf(count), 0, RoundingMode.DOWN)
      .intValueExact();
  }

  void act(long id, Hiring.Portal request) {
    require(request.test() != null, "Choose an assessment");
    var rows = db.queryForList(QUERY + " and t.id=?", id, request.test());
    require(rows.size() == 1, "Assessment unavailable");
    var test = rows.getFirst();
    var now = OffsetDateTime.now();
    var expiry = instant(test.get("expires"));
    var deadline = instant(test.get("deadline"));
    require(
      test.get("submitted") == null && now.isBefore(expiry),
      "Assessment closed"
    );
    String kind;
    if (request.action().equals("start")) {
      require(deadline == null, "Already started");
      var questions = new ArrayList<>(
        Arrays.asList(read(test.get("questions"), Question[].class))
      );
      Collections.shuffle(questions);
      var end = now.plusMinutes((int) test.get("minutes"));
      db.update(
        "update test_attempts set started=?,deadline=?,question_order=? where id=?",
        now,
        end.isBefore(expiry) ? end : expiry,
        json(questions),
        request.test()
      );
      kind = "Assessment started";
    } else {
      require(
        deadline != null && now.isBefore(deadline),
        "Deadline passed or not started"
      );
      if (request.action().equals("focus")) {
        kind = "Assessment tab hidden";
      } else {
        require(request.action().equals("submit"), "Unknown action");
        Question[] questions = read(
          test.get("question_order"),
          Question[].class
        );
        List<String> answers = request.answers();
        require(
          answers != null && answers.size() == questions.length,
          "Submit every question"
        );
        int auto = 0;
        boolean manual = false;
        for (int i = 0; i < questions.length; i++) {
          Question q = questions[i];
          String answer = answers.get(i);
          if (!q.objective()) {
            manual = true;
            continue;
          }
          if (answer.isBlank()) continue;
          require(
            answer.matches("[0-5]") &&
              Integer.parseInt(answer) < q.options.size(),
            "Invalid choice"
          );
          auto +=
            Integer.parseInt(answer) == q.correct
              ? 100
              : -((int) test.get("penalty"));
        }
        Integer score = manual ? null : percent(auto, 0, questions.length);
        db.update(
          "update test_attempts set answers=?,submitted=?,automatic=?,score=?,passed=? where id=?",
          json(answers),
          now,
          auto,
          score,
          manual ? null : score >= (int) test.get("pass_percent"),
          request.test()
        );
        kind = "Assessment submitted";
      }
    }
    db.update(
      "insert into hiring_events(applicant,kind,detail) values(?,?,?)",
      id,
      kind,
      request.test().toString()
    );
  }

  void grade(long id, Grade input) {
    long me = access.id();
    var rows = db.queryForList(
      QUERY +
        " and t.id=? and t.evaluator=? and t.submitted is not null and t.score is null",
      id,
      input.test,
      me
    );
    require(
      !rows.isEmpty(),
      "Only the assigned evaluator can score an ungraded submission"
    );
    var row = rows.getFirst();
    var q = read(row.get("question_order"), Question[].class);
    require(
      input.points <=
        Arrays.stream(q)
          .filter(x -> !x.objective())
          .count() *
          100,
      "Points exceed the manual maximum"
    );
    int score = percent((int) row.get("automatic"), input.points, q.length);
    db.update(
      "update test_attempts set manual=?,score=?,passed=?,review=? where id=?",
      input.points,
      score,
      score >= (int) row.get("pass_percent"),
      input.review,
      input.test
    );
    db.update(
      "insert into hiring_events(applicant,actor,kind,detail) values(?,?,'Assessment graded',?)",
      id,
      me,
      input.test.toString()
    );
    access.log("Graded assessment " + input.test);
  }

  List<Map<String, Object>> list(long id, boolean staff) {
    var tests = db.queryForList(QUERY + " order by invited desc", id);
    for (var t : tests) {
      Object ordered = t.remove("question_order");
      t.remove("questions");
      var deadline = instant(t.get("deadline"));
      boolean submitted = t.get("submitted") != null;
      boolean open = OffsetDateTime.now().isBefore(
        deadline == null ? instant(t.get("expires")) : deadline
      );
      t.put(
        "state",
        submitted
          ? t.get("score") == null
            ? "In review"
            : "Graded"
          : !open
            ? "Expired"
            : deadline == null
              ? "Invited"
              : "In progress"
      );
      if (
        ordered != null &&
        ((!submitted && open && !staff) || (submitted && staff))
      ) {
        var questions = read(ordered, Question[].class);
        t.put(
          "items",
          Arrays.stream(questions)
            .map(q ->
              Map.of(
                "section",
                q.section,
                "prompt",
                q.prompt,
                "kind",
                q.kind,
                "options",
                q.options
              )
            )
            .toList()
        );
      }
      if (staff && submitted) t.put(
        "answers",
        read(t.get("answers"), String[].class)
      );
      if (!staff) t.keySet().retainAll(
        Set.of(
          "id",
          "title",
          "minutes",
          "penalty",
          "pass_percent",
          "expires",
          "deadline",
          "submitted",
          "items",
          "score",
          "passed",
          "state"
        )
      );
    }
    return tests;
  }
}
