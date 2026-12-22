package com.peoplecore.onboarding;

import static com.peoplecore.identity.Access.require;

import com.peoplecore.documents.Documents;
import com.peoplecore.identity.Access;
import com.peoplecore.workflow.Notifications;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional
public class Joining {

  private final Access access;
  private final JdbcTemplate db;
  private final Documents docs;
  private final Notifications notices;

  Joining(
    Access access,
    JdbcTemplate db,
    Documents docs,
    Notifications notices
  ) {
    this.access = access;
    this.db = db;
    this.docs = docs;
    this.notices = notices;
  }

  private boolean hr(long me) {
    return (
      (!access.shared() ||
        access.grant().permissions().contains("people.write")) &&
      db.queryForObject(
        "select access_role in ('ADMIN','HR') from employees where id=?",
        Boolean.class,
        me
      )
    );
  }

  private long officer() {
    long me = access.id();
    require(hr(me), "HR access required");
    return me;
  }

  record Template(
    @NotBlank @Size(max = 100) String title,
    @NotBlank String department,
    @NotBlank @Size(max = 3000) String agreement,
    @NotBlank @Size(max = 3000) String policy,
    @NotBlank @Size(max = 200) String hr_task,
    @NotBlank @Size(max = 200) String it_task,
    @Size(max = 120) String evidence
  ) {}

  record Setup(
    @Positive long applicant,
    @NotNull UUID template,
    @Positive long buddy,
    @Positive long hr,
    @Positive long it,
    @NotNull @Future LocalDateTime induction,
    @NotNull LocalDate probation,
    @NotBlank @Size(max = 200) String equipment
  ) {}

  UUID template(Template t) {
    long me = officer();
    UUID id = UUID.randomUUID();
    require(
      db.update(
        "insert into joining_templates(id,department,title,agreement,policy,hr_task,it_task,evidence,author) select ?,name,?,?,?,?,?,?,? from departments where name=?",
        id,
        t.title,
        t.agreement,
        t.policy,
        t.hr_task,
        t.it_task,
        t.evidence == null || t.evidence.isBlank() ? null : t.evidence,
        me,
        t.department
      ) == 1,
      "Unknown department"
    );
    access.log("Created onboarding template " + id);
    return id;
  }

  private static final String PLAN = """
  select p.id,p.applicant,p.induction,p.probation,p.equipment,p.acknowledged,p.witness,t.title,t.policy,t.agreement,t.evidence,e.name as buddy
  from joining_plans p join joining_templates t on t.id=p.template_id join employees e on e.id=p.buddy
  """;

  Map<String, Object> board() {
    long me = access.id();
    Map<String, Object> model = new HashMap<>();
    model.put(
      "tasks",
      db.queryForList(
        """
        select k.id,k.team,k.completed,a.name,j.title,p.induction,p.equipment,
        case when k.team='HR' then t.hr_task else t.it_task end as instruction
        from joining_tasks k join joining_plans p on p.id=k.plan_id join joining_templates t on t.id=p.template_id
        join applications a on a.id=p.applicant join jobs j on j.id=a.job
        where k.assignee=? and a.stage='Onboarding' order by p.induction
        """,
        me
      )
    );
    if (hr(me)) {
      model.put(
        "templates",
        db.queryForList("select * from joining_templates order by title")
      );
      model.put(
        "plans",
        db.queryForList(
          PLAN +
            " join applications a on a.id=p.applicant where a.stage='Onboarding' order by p.induction"
        )
      );
      model.put(
        "steps",
        db.queryForList(
          "select k.id,k.plan_id,k.team,k.completed,e.name from joining_tasks k join employees e on e.id=k.assignee join joining_plans p on p.id=k.plan_id join applications a on a.id=p.applicant where a.stage='Onboarding'"
        )
      );
      model.put(
        "documents",
        db.queryForList(
          "select d.id,d.title,d.state,d.applicant from private_documents d join applications a on a.id=d.applicant where a.stage='Onboarding' order by d.created desc"
        )
      );
    }
    return model;
  }

  UUID start(Setup s) {
    long me = officer();
    require(
      !db
        .queryForList(
          """
          select a.id from applications a join jobs j on j.id=a.job
          where a.stage='Onboarding' and a.id=? and exists(select 1 from joining_templates where id=? and department=j.department) for update
          """,
          s.applicant,
          s.template
        )
        .isEmpty(),
      "Choose a matching department checklist for an onboarding candidate"
    );
    require(
      s.probation.compareTo(s.induction.toLocalDate()) >= 0,
      "Probation must end after induction"
    );
    for (long id : List.of(s.hr, s.it, s.buddy))
      require(
        !db
          .queryForList("select id from employees where id=? and active", id)
          .isEmpty(),
        "Inactive assignee"
      );
    require(hr(s.hr), "Select an HR assignee");
    UUID plan = UUID.randomUUID();
    db.update(
      "insert into joining_plans(id,applicant,template_id,buddy,induction,probation,equipment,created_by) values(?,?,?,?,?,?,?,?)",
      plan,
      s.applicant,
      s.template,
      s.buddy,
      s.induction,
      s.probation,
      s.equipment,
      me
    );
    for (String team : List.of("HR", "IT")) {
      UUID task = UUID.randomUUID();
      long assignee = team.equals("HR") ? s.hr : s.it;
      db.update(
        "insert into joining_tasks(id,plan_id,team,assignee) values(?,?,?,?)",
        task,
        plan,
        team,
        assignee
      );
      notices.notifyUser(
        assignee,
        "joining:" + task,
        "You have a new " + team + " onboarding task."
      );
    }
    access.log("Started onboarding " + plan);
    return plan;
  }

  void complete(UUID task) {
    long me = access.id();
    require(
      db.update(
        """
        update joining_tasks set completed=current_timestamp where id=? and assignee=? and completed is null and plan_id in
        (select p.id from joining_plans p join applications a on a.id=p.applicant where a.stage='Onboarding')
        """,
        task,
        me
      ) == 1,
      "Task unavailable or already finished"
    );
    access.log("Completed onboarding task " + task);
  }

  public Map<String, Object> portal(long applicant) {
    var list = db.queryForList(PLAN + " where p.applicant=?", applicant);
    if (list.isEmpty()) return Map.of();
    var row = list.getFirst();
    row.remove("applicant");
    row.remove("witness");
    row.put(
      "documents",
      db.queryForList(
        "select title,state from private_documents where applicant=? order by created desc",
        applicant
      )
    );
    return row;
  }

  public void accept(long applicant, UUID plan) {
    require(
      db.update(
        "update joining_plans set acknowledged=current_timestamp where applicant=? and id=? and acknowledged is null",
        applicant,
        plan
      ) == 1,
      "Agreement unavailable or previously accepted"
    );
    db.update(
      "insert into hiring_events(applicant,kind,detail) values(?,'Agreement and policy accepted',?)",
      applicant,
      plan.toString()
    );
  }

  void witness(UUID plan) {
    long me = officer();
    require(
      db.update(
        """
        update joining_plans set acknowledged=current_timestamp,witness=? where id=? and acknowledged is null and applicant in
        (select id from applications where portal_hash is null and stage='Onboarding')
        """,
        me,
        plan
      ) == 1,
      "Only offline hires may use witnessed acceptance"
    );
    access.log("Witnessed offline agreement and policy acceptance " + plan);
  }

  public UUID upload(long applicant, boolean offline, MultipartFile file) {
    Long actor = offline ? officer() : null;
    db.queryForList(
      "select id from applications where id=? for update",
      applicant
    );
    var titles = db.queryForList(
      """
      select t.evidence from joining_templates t join joining_plans p on p.template_id=t.id join applications a on a.id=p.applicant
      where a.stage='Onboarding' and a.id=? and t.evidence is not null and ((a.portal_hash is null)=?)
      """,
      String.class,
      applicant,
      offline
    );
    require(!titles.isEmpty(), "No evidence requested");
    return docs.evidence(applicant, actor, titles.getFirst(), file);
  }

  // Lock first. A matching retry observes the existing hire without issuing credentials again.
  public boolean converted(
    long applicant,
    String name,
    String email,
    String title,
    String department,
    LocalDate joined
  ) {
    officer();
    var rows = db.queryForList(
      """
      select a.name,a.email,a.stage,a.employee_id,j.title,j.department from applications a join jobs j on j.id=a.job where a.id=? for update
      """,
      applicant
    );
    require(!rows.isEmpty(), "Unknown applicant");
    var a = rows.getFirst();
    require(
      a.get("name").equals(name) &&
        a.get("email").equals(email) &&
        a.get("title").equals(title) &&
        a.get("department").equals(department),
      "Use the original candidate and position details"
    );
    if (a.get("employee_id") != null) {
      require(
        !db
          .queryForList(
            "select id from employees where id=? and email=? and joined=?",
            a.get("employee_id"),
            email,
            joined
          )
          .isEmpty(),
        "Hire already completed with different details"
      );
      return true;
    }
    require(
      a.get("stage").equals("Onboarding"),
      "Move the accepted offer to onboarding first"
    );
    require(
      !db
        .queryForList(
          """
          select p.id from joining_plans p join joining_templates t on t.id=p.template_id join employees b on b.id=p.buddy
          where p.applicant=? and p.acknowledged is not null and p.probation>=? and b.active
          and (select count(*) from joining_tasks k where k.plan_id=p.id and k.completed is not null)=2
          and (t.evidence is null or exists(select 1 from private_documents d where d.applicant=p.applicant and d.category='Joining evidence' and d.state='Approved'))
          """,
          applicant,
          joined
        )
        .isEmpty(),
      "Finish onboarding tasks, acknowledgement and any required document review first"
    );
    return false;
  }

  public void finish(long applicant) {
    long actor = officer();
    var p = db.queryForMap(PLAN + " where p.applicant=?", applicant);
    long employee = db.queryForObject(
      "select employee_id from applications where id=?",
      Long.class,
      applicant
    );
    db.update(
      "update employees set probation_end=? where id=?",
      p.get("probation"),
      employee
    );
    docs.receipt(
      applicant,
      employee,
      actor,
      "Agreement and policy acknowledgement\nPlan " +
        p.get("id") +
        "\nAccepted " +
        p.get("acknowledged") +
        "\n" +
        (p.get("witness") == null
          ? "Candidate portal"
          : "Witnessed by employee #" + p.get("witness")) +
        "\n\n" +
        p.get("agreement") +
        "\n\n" +
        p.get("policy")
    );
    notices.notifyUser(
      employee,
      "welcome:" + applicant,
      "Your joining agreement and policy receipt are in Documents."
    );
  }
}
