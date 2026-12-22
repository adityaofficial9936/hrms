package com.peoplecore.operations;

import static com.peoplecore.identity.Access.require;

import jakarta.validation.constraints.*;
import java.math.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class Projects {

  private final Operations o;
  private final JdbcTemplate db;

  Projects(Operations o) {
    this.o = o;
    db = o.db;
  }

  record Client(@NotBlank @Size(max = 100) String name) {}

  record Project(
    @NotNull UUID client,
    @NotBlank @Size(max = 100) String name,
    @NotNull
    @PositiveOrZero
    @Digits(integer = 12, fraction = 2)
    BigDecimal hourly
  ) {}

  record Member(@NotNull UUID project, @Positive long employee) {}

  record Task(@NotNull UUID project, @NotBlank @Size(max = 100) String name) {}

  record Work(
    @NotNull UUID task,
    @NotNull LocalDate worked,
    @Min(1) @Max(1440) int minutes,
    boolean billable,
    @NotBlank @Size(max = 300) String description
  ) {}

  enum Action {
    Submit,
    Correct,
    Approve,
    Return,
  }

  record Change(
    @Positive int revision,
    @NotNull Action action,
    @Min(1) @Max(1440) Integer minutes,
    @Size(max = 300) String note
  ) {}

  Map<String, Object> board() {
    long actor = o.access.id();
    boolean staff = o.staff(actor);
    var entries = db.queryForList(
      """
      select w.id,w.employee,e.name,w.worked,w.minutes,w.billable,w.description,w.state,w.revision,w.feedback,
      t.name as task_name,p.name as project_name,p.id as project,p.currency,case when ? then p.hourly end as hourly
      from work_entries w join employees e on e.id=w.employee join project_tasks t on t.id=w.task join projects p on p.id=t.project
      where ? or w.employee=? or (? and w.state<>'Draft' and
      """ +
        Operations.REVIEW +
        ") order by w.worked desc,e.name",
      staff,
      staff,
      actor,
      o.permission("operations.review"),
      actor,
      actor
    );
    for (var row : entries) {
      if (staff) row.put(
        "cost",
        ((BigDecimal) row.remove("hourly"))
          .multiply(BigDecimal.valueOf((int) row.get("minutes")))
          .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP)
      );
      row.put(
        "canReview",
        row.get("state").equals("Submitted") &&
          o.reviews(actor, (long) row.get("employee"))
      );
    }
    return Map.of(
      "staff",
      staff,
      "today",
      o.today(),
      "currency",
      o.org.settings().currency(),
      "entries",
      entries,
      "clients",
      staff
        ? db.queryForList("select id,name from clients order by name")
        : List.of(),
      "projects",
      db.queryForList(
        "select p.id,p.name,c.name as client_name from projects p join clients c on c.id=p.client where ? or exists(select 1 from project_members m where m.project=p.id and m.employee=?) order by p.name",
        staff,
        actor
      ),
      "members",
      staff
        ? db.queryForList(
            "select m.employee,e.name,m.project from project_members m join employees e on e.id=m.employee order by e.name"
          )
        : List.of(),
      "tasks",
      db.queryForList(
        "select t.id,t.name,t.project,p.name as project_name,m.employee is not null as assigned from project_tasks t join projects p on p.id=t.project left join project_members m on m.project=t.project and m.employee=? where ? or m.employee is not null order by p.name,t.name",
        actor,
        staff
      )
    );
  }

  UUID client(Client c) {
    o.write("people.write");
    UUID id = UUID.randomUUID();
    db.update("insert into clients(id,name) values(?,?)", id, c.name.strip());
    o.access.log("Added client " + id);
    return id;
  }

  UUID project(Project p) {
    o.write("people.write");
    UUID id = UUID.randomUUID();
    require(
      o.exists("select 1 from clients where id=?", p.client),
      "Unknown client"
    );
    db.update(
      "insert into projects(id,client,name,hourly,currency) values(?,?,?,?,?)",
      id,
      p.client,
      p.name.strip(),
      p.hourly,
      o.org.settings().currency()
    );
    o.access.log("Created project " + id);
    return id;
  }

  void checkProject(UUID project) {
    require(
      o.exists("select 1 from projects where id=?", project),
      "Unknown project"
    );
  }

  void member(Member m) {
    o.write("people.write");
    checkProject(m.project);
    o.active(m.employee);
    db.update(
      "insert into project_members(id,project,employee) values(?,?,?)",
      UUID.randomUUID(),
      m.project,
      m.employee
    );
    o.changed(
      m.employee,
      "Project membership " + m.project + " " + m.employee,
      "You have been assigned to a project."
    );
  }

  UUID task(Task t) {
    o.write("people.write");
    checkProject(t.project);
    UUID id = UUID.randomUUID();
    db.update(
      "insert into project_tasks(id,project,name) values(?,?,?)",
      id,
      t.project,
      t.name.strip()
    );
    o.access.log("Created task " + id);
    return id;
  }

  private void capacity(long actor, LocalDate day, int delta) {
    int used = db.queryForObject(
      "select coalesce(sum(minutes),0) from work_entries where employee=? and worked=?",
      Integer.class,
      actor,
      day
    );
    require(used + delta <= 1440, "Daily total exceeds 24 hours");
  }

  UUID work(Work w) {
    long actor = o.write(null);
    o.allow(
      o.exists(
        "select 1 from project_tasks t join project_members m on m.project=t.project where t.id=? and m.employee=?",
        w.task,
        actor
      )
    );
    require(!w.worked.isAfter(o.today()), "Choose today or earlier");
    capacity(actor, w.worked, w.minutes);
    UUID id = UUID.randomUUID();
    db.update(
      "insert into work_entries(id,task,employee,worked,minutes,billable,description,state) values(?,?,?,?,?,?,?,'Draft')",
      id,
      w.task,
      actor,
      w.worked,
      w.minutes,
      w.billable,
      w.description.strip()
    );
    o.access.log("Created time entry " + id);
    return id;
  }

  void change(UUID id, Change c) {
    long actor = o.write(null);
    var rows = db.queryForList(
      "select employee,worked,minutes,state,revision from work_entries where id=? for update",
      id
    );
    require(!rows.isEmpty(), "Unknown entry");
    var w = rows.getFirst();
    long owner = (long) w.get("employee");
    boolean review = c.action == Action.Approve || c.action == Action.Return;
    o.allow(review ? o.reviews(actor, owner) : actor == owner);
    String state = (String) w.get("state");
    require(
      c.revision == (int) w.get("revision") &&
        (review
          ? state.equals("Submitted")
          : state.equals("Draft") ||
            (state.equals("Returned") && c.action == Action.Correct)),
      "Entry locked or changed"
    );
    if (c.action == Action.Correct) {
      require(
        c.minutes != null && c.note != null && !c.note.isBlank(),
        "Minutes and description required"
      );
      capacity(
        actor,
        ((java.sql.Date) w.get("worked")).toLocalDate(),
        c.minutes - (int) w.get("minutes")
      );
      db.update(
        "update work_entries set minutes=?,description=?,state='Draft',revision=revision+1 where id=?",
        c.minutes,
        c.note.strip(),
        id
      );
    } else {
      require(
        c.action != Action.Return || (c.note != null && !c.note.isBlank()),
        "Enter a correction request"
      );
      String next =
        c.action == Action.Submit
          ? "Submitted"
          : c.action == Action.Return
            ? "Returned"
            : "Approved";
      db.update(
        "update work_entries set state=?,reviewer=?,feedback=?,revision=revision+1 where id=?",
        next,
        review ? actor : null,
        review ? c.note : null,
        id
      );
    }
    String key = "Time " + c.action + " " + id + " " + c.revision;
    if (review) o.changed(owner, key, "Your project time has been reviewed.");
    else o.access.log(key);
  }
}
