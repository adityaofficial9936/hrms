package com.peoplecore.development;

import static com.peoplecore.identity.Access.require;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.net.URI;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class Learning {

  private final Development d;
  private final JdbcTemplate db;
  private static final String GRANT = "people.write";

  Learning(Development d) {
    this.d = d;
    this.db = d.db;
  }

  record Course(
    UUID id,
    @NotBlank @Size(max = 100) String title,
    @NotBlank @Size(max = 60) String category,
    @NotBlank @Size(max = 80) String skill,
    @NotBlank @Size(max = 4000) String lesson,
    @Size(max = 500) String video,
    UUID material,
    @NotBlank @Size(max = 400) String question,
    @NotBlank @Size(max = 120) String solution
  ) {}

  record Assign(
    @NotEmpty @Size(max = 100) List<@NotNull @Positive Long> learners,
    @NotNull LocalDate due,
    boolean mandatory,
    @NotNull
    @PositiveOrZero
    @Digits(integer = 12, fraction = 2)
    BigDecimal expense
  ) {}

  record Answer(@NotBlank @Size(max = 120) String answer) {}

  record Feedback(
    @Min(1) @Max(5) int stars,
    @NotBlank @Size(max = 400) String feedback
  ) {}

  record Outcome(boolean passed, UUID certificate) {}

  Map<String, Object> board() {
    long actor = d.access.id();
    boolean staff = d.staff(actor, GRANT);
    var settings = d.org.settings();
    var courses = db.queryForList(
      """
      select c.id,c.title,c.revision,c.category,c.skill,c.lesson,c.video,c.material,c.question,p.extension
      from courses c left join private_documents p on p.id=c.material
      where ? or exists(select 1 from enrollments e where e.course_id=c.id and e.learner=?)
      order by c.title,c.revision desc
      """,
      staff,
      actor
    );
    var rows = db.queryForList(
      """
      select e.id,e.course_id,e.learner,m.name,e.due,e.mandatory,e.started,e.attempts,e.completed,e.certificate,e.recipient,e.stars,e.feedback,
      case when ? then e.expense end as expense,e.currency from enrollments e join employees m on m.id=e.learner
      where ? or e.learner=? order by e.due,m.name
      """,
      staff,
      staff,
      actor
    );
    var materials = staff
      ? db.queryForList(
          "select id,title,revision from private_documents where category='Policy' and state='Approved' and (expires is null or expires>=current_date) order by title"
        )
      : List.of();
    return Map.of(
      "staff",
      staff,
      "today",
      d.today(),
      "currency",
      settings.currency(),
      "company",
      settings.display_name(),
      "courses",
      courses,
      "enrollments",
      rows,
      "materials",
      materials
    );
  }

  UUID publish(Course c) {
    long actor = d.write(GRANT);
    if (c.id != null && d.exists("select 1 from courses where id=?", c.id)) {
      require(
        d.exists(
          """
          select 1 from courses where id=? and author=? and title=? and category=? and skill=? and lesson=?
          and video is not distinct from ? and material is not distinct from ? and question=? and solution=?
          """,
          c.id,
          actor,
          c.title.strip(),
          c.category.strip(),
          c.skill.strip(),
          c.lesson.strip(),
          c.video,
          c.material,
          c.question.strip(),
          c.solution.strip()
        ),
        "Course reference already used"
      );
      return c.id;
    }
    if (c.video != null) {
      try {
        var uri = URI.create(c.video);
        require(
          "https".equalsIgnoreCase(uri.getScheme()) &&
            uri.getHost() != null &&
            uri.getUserInfo() == null,
          "Use an HTTPS lesson link without credentials"
        );
      } catch (IllegalArgumentException ex) {
        require(false, "Invalid lesson URL");
      }
    }
    if (c.material != null) require(
      d.exists(
        "select 1 from private_documents where id=? and category='Policy' and state='Approved' and (expires is null or expires>=current_date)",
        c.material
      ),
      "Select an approved company policy"
    );
    String title = c.title.strip();
    int revision = db.queryForObject(
      "select coalesce(max(revision),0)+1 from courses where title=?",
      Integer.class,
      title
    );
    UUID id = c.id == null ? UUID.randomUUID() : c.id;
    db.update(
      "insert into courses(id,author,title,revision,category,skill,lesson,video,material,question,solution) values(?,?,?,?,?,?,?,?,?,?,?)",
      id,
      actor,
      title,
      revision,
      c.category.strip(),
      c.skill.strip(),
      c.lesson.strip(),
      c.video,
      c.material,
      c.question.strip(),
      c.solution.strip()
    );
    d.access.log("Published training version " + id);
    return id;
  }

  void assign(UUID course, Assign a) {
    long actor = d.write(GRANT);
    require(
      d.exists("select 1 from courses where id=?", course),
      "Unknown course version"
    );
    String currency = d.org.settings().currency();
    for (long id : new LinkedHashSet<>(a.learners)) {
      require(
        d.exists("select 1 from employees where active and id=?", id),
        "Employee unavailable"
      );
      if (
        d.exists(
          "select 1 from enrollments where course_id=? and learner=?",
          course,
          id
        )
      ) {
        require(
          d.exists(
            "select 1 from enrollments where course_id=? and learner=? and due=? and expense=? and mandatory=? and currency=?",
            course,
            id,
            a.due,
            a.expense,
            a.mandatory,
            currency
          ),
          "Already assigned with different details"
        );
        continue;
      }
      require(!a.due.isBefore(d.today()), "Choose today or a future due date");
      UUID enrollment = UUID.randomUUID();
      db.update(
        "insert into enrollments(id,course_id,learner,assigned_by,due,mandatory,expense,currency) values(?,?,?,?,?,?,?,?)",
        enrollment,
        course,
        id,
        actor,
        a.due,
        a.mandatory,
        a.expense,
        currency
      );
      d.notices.notifyUser(
        id,
        "training:" + enrollment,
        (a.mandatory ? "Mandatory training" : "Training") +
          " assigned. Due " +
          a.due
      );
      d.access.log("Assigned training " + enrollment);
    }
  }

  void start(UUID id) {
    long actor = d.write(null);
    require(
      db.update(
        "update enrollments set started=coalesce(started,current_timestamp) where id=? and learner=?",
        id,
        actor
      ) == 1,
      "Assignment unavailable"
    );
  }

  Outcome complete(UUID id, Answer a) {
    long actor = d.write(null);
    var rows = db.queryForList(
      "select course_id,certificate,started from enrollments where id=? and learner=? for update",
      id,
      actor
    );
    require(
      !rows.isEmpty() && rows.getFirst().get("started") != null,
      "Start your assigned lesson first"
    );
    var record = rows.getFirst();
    if (record.get("certificate") != null) return new Outcome(
      true,
      (UUID) record.get("certificate")
    );
    String solution = db.queryForObject(
      "select solution from courses where id=?",
      String.class,
      record.get("course_id")
    );
    if (!solution.equalsIgnoreCase(a.answer.strip())) {
      db.update("update enrollments set attempts=attempts+1 where id=?", id);
      return new Outcome(false, null);
    }
    UUID certificate = UUID.randomUUID();
    require(
      db.update(
        "update enrollments set completed=current_timestamp,attempts=attempts+1,certificate=?,recipient=(select name from employees where id=?) where id=? and completed is null",
        certificate,
        actor,
        id
      ) == 1,
      "Already completed"
    );
    d.access.log("Completed training " + id);
    d.notices.notifyUser(
      actor,
      "certificate:" + id,
      "Your training certificate is ready."
    );
    return new Outcome(true, certificate);
  }

  void feedback(UUID id, Feedback f) {
    long actor = d.write(null);
    require(
      db.update(
        "update enrollments set stars=?,feedback=? where id=? and learner=? and completed is not null and stars is null",
        f.stars,
        f.feedback.strip(),
        id,
        actor
      ) == 1,
      "Feedback requires a completed course without prior feedback"
    );
    d.access.log("Recorded training feedback " + id);
  }
}
