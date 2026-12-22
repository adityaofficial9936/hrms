package com.peoplecore.development;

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
class Performance {

  private static final String GRANT = "reviews.write";
  private final Development d;
  private final JdbcTemplate db;

  Performance(Development d) {
    this.d = d;
    db = d.db;
  }

  record Cycle(
    @NotBlank @Size(max = 100) String title,
    @NotNull
    @Pattern(regexp = "Monthly|Quarterly|Annual|Custom")
    String cadence,
    @NotNull LocalDate starts,
    @NotNull LocalDate ends,
    @Min(2) @Max(10) int scale,
    @Min(0) @Max(99) int selfWeight,
    @Min(0) @Max(99) int peerWeight
  ) {}

  record Assignment(@Positive long employee, @Positive long lead, Long peer) {}

  record Goal(
    @NotNull @Pattern(regexp = "Goal|OKR|KPI|Team") String kind,
    @NotBlank @Size(max = 300) String objective,
    @Min(1) int target
  ) {}

  record Progress(@NotNull @Min(0) Integer achieved) {}

  record Rating(
    @Min(1) @Max(10) int rating,
    @NotBlank @Size(max = 1000) String remarks
  ) {}

  record Result(
    @NotBlank @Size(max = 1000) String summary,
    @NotNull
    @Pattern(
      regexp = "Development|Improvement|Promotion review|Compensation review"
    )
    String recommendation,
    LocalDate due,
    @Digits(integer = 2, fraction = 2) BigDecimal calibrated
  ) {}

  record File(
    UUID id,
    UUID cycle,
    long employee,
    long lead,
    Long peer,
    LocalDate starts,
    LocalDate ends,
    boolean closed,
    int scale,
    int selfWeight,
    int peerWeight
  ) {}

  private static final String SOURCE =
    " from appraisals a join review_cycles c on c.id=a.cycle_id join employees e on e.id=a.employee ";
  private static final String VISIBLE = """
  where (? or a.employee=? or a.peer_id=? or (a.lead_id=? and exists(select 1 from employees m where m.id=a.lead_id and m.active and (m.access_role in ('HR','ADMIN') or (m.access_role='MANAGER' and m.department=e.department)))))
  """;

  Map<String, Object> board() {
    long me = d.access.id();
    boolean staff = d.staff(me, GRANT);
    Object[] args = { staff, me, me, d.permission(GRANT) ? me : -1L };
    var files = db.queryForList(
      "select a.id,a.employee,a.cycle_id,a.lead_id,e.name,c.title,c.scale_max,c.starts,c.ends,c.closed_at,c.self_weight,c.peer_weight,case when a.peer_id=? then true else false end as peer_task,a.published_at,exists(select 1 from evaluations ev where ev.appraisal=a.id) as frozen " +
        SOURCE +
        VISIBLE +
        " order by c.ends desc,e.name",
      me,
      args[0],
      args[1],
      args[2],
      args[3]
    );
    var goals = db.queryForList(
      "select g.id,g.appraisal,g.kind,g.objective,g.target_value,g.achieved " +
        SOURCE +
        " join review_goals g on g.appraisal=a.id " +
        VISIBLE +
        " order by g.objective",
      args
    );
    var ratings = db.queryForList(
      "select v.appraisal,v.role_name,v.rating,v.remarks,v.submitted " +
        SOURCE +
        " join evaluations v on v.appraisal=a.id " +
        VISIBLE +
        " and (v.reviewer=? or (? and a.employee<>? and a.lead_id<>? and (a.peer_id is null or a.peer_id<>?)))",
      args[0],
      args[1],
      args[2],
      args[3],
      me,
      staff,
      me,
      me,
      me
    );
    var results = db.queryForList(
      "select a.id,a.result,a.summary,a.recommendation,a.plan_due " +
        SOURCE +
        VISIBLE +
        " and a.published_at is not null and (a.peer_id is null or a.peer_id<>?) and (? or a.employee=? or a.lead_id=?)",
      args[0],
      args[1],
      args[2],
      args[3],
      me,
      staff,
      me,
      me
    );
    var cycles = staff
      ? db.queryForList(
          "select id,title,cadence,starts,ends,scale_max,self_weight,peer_weight,closed_at from review_cycles order by starts desc"
        )
      : List.of();
    d.access.log("Viewed assigned performance records");
    return Map.of(
      "staff",
      staff,
      "today",
      d.today(),
      "files",
      files,
      "cycles",
      cycles,
      "goals",
      goals,
      "ratings",
      ratings,
      "results",
      results
    );
  }

  UUID create(Cycle c) {
    long actor = d.write(GRANT);
    require(
      !c.ends.isBefore(c.starts) &&
        !c.ends.isBefore(d.today()) &&
        c.selfWeight + c.peerWeight < 100,
      "Choose valid dates and leave weight for the manager"
    );
    UUID id = UUID.randomUUID();
    db.update(
      "insert into review_cycles(id,title,cadence,starts,ends,scale_max,self_weight,peer_weight,author) values(?,?,?,?,?,?,?,?,?)",
      id,
      c.title.strip(),
      c.cadence,
      c.starts,
      c.ends,
      c.scale,
      c.selfWeight,
      c.peerWeight,
      actor
    );
    d.access.log("Created review cycle " + id);
    return id;
  }

  boolean manager(long lead, long emp) {
    return d.exists(
      "select 1 from employees m join employees e on e.id=? where m.id=? and m.active and e.active and m.id<>e.id and (m.access_role in ('ADMIN','HR') or (m.access_role='MANAGER' and m.department=e.department))",
      emp,
      lead
    );
  }

  UUID assign(UUID cycle, Assignment a) {
    d.write(GRANT);
    require(
      manager(a.lead, a.employee),
      "Choose an eligible manager for this employee"
    );
    require(
      d.exists(
        "select 1 from review_cycles where id=? and ends>=? and closed_at is null and ((peer_weight=0 and ?) or (peer_weight>0 and not ?))",
        cycle,
        d.today(),
        a.peer == null,
        a.peer == null
      ),
      "Check cycle dates and peer requirement"
    );
    if (a.peer != null) require(
      a.peer != a.employee &&
        a.peer != a.lead &&
        d.exists("select 1 from employees where active and id=?", a.peer),
      "Choose a different active peer"
    );
    UUID id = UUID.randomUUID();
    db.update(
      "insert into appraisals(id,cycle_id,employee,lead_id,peer_id) values(?,?,?,?,?)",
      id,
      cycle,
      a.employee,
      a.lead,
      a.peer
    );
    d.notices.notifyUser(
      a.employee,
      "cycle:" + id,
      "A performance cycle is available."
    );
    d.notices.notifyUser(
      a.lead,
      "lead:" + id,
      "You are assigned to a performance review."
    );
    if (a.peer != null) d.notices.notifyUser(
      a.peer,
      "peer:" + id,
      "You are assigned to a peer review."
    );
    d.access.log("Assigned appraisal " + id);
    return id;
  }

  File file(UUID id) {
    var list = db.query(
      "select a.*,c.starts,c.ends,c.closed_at,c.scale_max,c.self_weight,c.peer_weight " +
        SOURCE +
        " where a.id=?",
      (r, i) ->
        new File(
          id,
          r.getObject("cycle_id", UUID.class),
          r.getLong("employee"),
          r.getLong("lead_id"),
          r.getObject("peer_id", Long.class),
          r.getObject("starts", LocalDate.class),
          r.getObject("ends", LocalDate.class),
          r.getTimestamp("closed_at") != null,
          r.getInt("scale_max"),
          r.getInt("self_weight"),
          r.getInt("peer_weight")
        ),
      id
    );
    require(!list.isEmpty(), "Review unavailable");
    return list.getFirst();
  }

  void active(File f) {
    var today = d.today();
    require(
      !f.closed && !today.isBefore(f.starts) && !today.isAfter(f.ends),
      "Review window is closed"
    );
  }

  void editable(File f, long actor) {
    active(f);
    require(
      actor == f.employee ||
        (actor == f.lead && d.permission(GRANT) && manager(actor, f.employee)),
      "Only the employee or assigned manager can edit goals"
    );
    require(
      !d.exists("select 1 from evaluations where appraisal=?", f.id),
      "Goals are frozen after the first evaluation"
    );
  }

  void goal(UUID id, Goal g) {
    long me = d.write(null);
    var f = file(id);
    editable(f, me);
    List<UUID> files = List.of(id);
    if (g.kind.equals("Team")) {
      require(me == f.lead, "Only the assigned manager can share a team goal");
      files = db.queryForList(
        "select a.id " +
          SOURCE +
          " where a.cycle_id=? and a.lead_id=? and e.active and e.department=(select department from employees where id=?)",
        UUID.class,
        f.cycle,
        me,
        f.employee
      );
    }
    for (var target : files) {
      editable(file(target), me);
      db.update(
        "insert into review_goals(id,appraisal,author,kind,objective,target_value) values(?,?,?,?,?,?)",
        UUID.randomUUID(),
        target,
        me,
        g.kind,
        g.objective.strip(),
        g.target
      );
    }
    d.access.log(
      "Created performance goals for " + files.size() + " assignments"
    );
  }

  void progress(UUID id, UUID goal, Progress p) {
    long actor = d.write(null);
    editable(file(id), actor);
    require(
      db.update(
        "update review_goals set achieved=? where id=? and appraisal=?",
        p.achieved,
        goal,
        id
      ) == 1,
      "Goal unavailable"
    );
    d.access.log("Updated goal " + goal);
  }

  void rate(UUID id, Rating r) {
    long actor = d.write(null);
    var f = file(id);
    active(f);
    String role =
      actor == f.employee && f.selfWeight > 0
        ? "Self"
        : actor == f.lead && d.permission(GRANT) && manager(actor, f.employee)
          ? "Manager"
          : Objects.equals(f.peer, actor)
            ? "Peer"
            : null;
    require(
      role != null &&
        r.rating <= f.scale &&
        d.exists("select 1 from employees where id=? and active", f.employee),
      "Not assigned or outside rating scale"
    );
    require(
      d.exists("select 1 from review_goals where appraisal=?", id),
      "Set goals before submitting feedback"
    );
    require(
      !d.exists(
        "select 1 from evaluations where appraisal=? and reviewer=?",
        id,
        actor
      ),
      "Assessment already submitted"
    );
    db.update(
      "insert into evaluations(id,appraisal,reviewer,role_name,rating,remarks) values(?,?,?,?,?,?)",
      UUID.randomUUID(),
      id,
      actor,
      role,
      r.rating,
      r.remarks.strip()
    );
    d.access.log("Submitted assigned evaluation " + id);
  }

  void close(UUID cycle) {
    long actor = d.write(GRANT);
    require(
      !d.exists(
        "select 1 from appraisals a join review_cycles c on c.id=a.cycle_id where a.cycle_id=? and c.ends>=? and (select count(*) from evaluations v where v.appraisal=a.id)<1+case when c.self_weight>0 then 1 else 0 end+case when c.peer_weight>0 then 1 else 0 end",
        cycle,
        d.today()
      ),
      "Finish all evaluations before closing"
    );
    require(
      db.update(
        "update review_cycles set closed_at=current_timestamp,closed_by=? where id=? and closed_at is null and starts<=?",
        actor,
        cycle,
        d.today()
      ) == 1,
      "Cycle unavailable"
    );
    d.access.log("Closed review cycle " + cycle);
  }

  void publish(UUID id, Result result) {
    long actor = d.write(GRANT);
    var f = file(id);
    require(
      actor != f.employee && actor != f.lead && !Objects.equals(actor, f.peer),
      "Independent HR or admin review required"
    );
    require(f.closed, "Close the review cycle first");
    var scores = db.queryForList(
      "select role_name,rating from evaluations where appraisal=?",
      id
    );
    int total = 0,
      weight = 0;
    for (var score : scores) {
      int w = switch (score.get("role_name").toString()) {
        case "Self" -> f.selfWeight;
        case "Peer" -> f.peerWeight;
        default -> 100 - f.peerWeight - f.selfWeight;
      };
      total += w * (Integer) score.get("rating");
      weight += w;
    }
    require(weight == 100, "Incomplete ratings");
    var value =
      result.calibrated == null
        ? BigDecimal.valueOf(total, 2)
        : result.calibrated;
    require(
      value.compareTo(BigDecimal.ONE) >= 0 &&
        value.compareTo(BigDecimal.valueOf(f.scale)) <= 0,
      "Result outside scale"
    );
    require(
      !result.recommendation.equals("Improvement") ||
        (result.due != null && !result.due.isBefore(d.today())),
      "Choose a follow-up date"
    );
    require(
      db.update(
        "update appraisals set result=?,summary=?,recommendation=?,plan_due=?,published_by=?,published_at=current_timestamp where id=? and published_at is null",
        value,
        result.summary.strip(),
        result.recommendation,
        result.due,
        actor,
        id
      ) == 1,
      "Already published"
    );
    d.notices.notifyUser(
      f.employee,
      "result:" + id,
      "Your appraisal result is available."
    );
    d.access.log(
      "Published appraisal " +
        id +
        (result.calibrated == null ? "" : " after calibration")
    );
  }
}
