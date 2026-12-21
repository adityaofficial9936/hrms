package com.peoplecore.workflow;

import static com.peoplecore.identity.Access.require;

import com.peoplecore.identity.Access;
import com.peoplecore.organization.Organization;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class Approvals {

  private final Access access;
  private final Organization org;
  private final Notifications alerts;
  private final JdbcTemplate db;

  Approvals(
    Access access,
    Organization org,
    Notifications alerts,
    JdbcTemplate db
  ) {
    this.access = access;
    this.org = org;
    this.alerts = alerts;
    this.db = db;
  }

  record Rule(
    @NotBlank @Size(max = 80) String label,
    @NotBlank @Size(max = 64) String route,
    @Min(1) @Max(720) int hours,
    @Positive @Digits(integer = 12, fraction = 2) BigDecimal threshold,
    @Min(0) int version
  ) {}

  record Submission(
    @NotNull UUID id,
    @NotNull UUID rule,
    @NotBlank @Size(max = 160) String subject,
    @NotNull
    @PositiveOrZero
    @Digits(integer = 12, fraction = 2)
    BigDecimal amount
  ) {}

  record Decision(
    @NotNull @Pattern(regexp = "Approved|Rejected|Delegated") String action,
    @NotNull @Size(max = 400) String note,
    Long delegate,
    OffsetDateTime expires
  ) {}

  private static final String LATEST =
    "select * from flow_rules f where version=(select max(version) from flow_rules where label=f.label)";
  private static final String ELIGIBLE = """
  e.active and (e.id=t.assignee or e.department=r.department) and e.access_role=t.required_role and (t.required_role<>'MANAGER' or e.department=r.department)
  and e.id=case when t.expires>current_timestamp then t.substitute else t.assignee end
  """;

  void publish(Rule r) {
    long me = access.id();
    org.lock();
    var roles = Arrays.asList(r.route.split("[+>]", -1));
    require(
      Set.of("MANAGER", "HR", "ADMIN", "RECRUITER").containsAll(roles) &&
        new HashSet<>(roles).size() == roles.size(),
      "Use each role once"
    );
    require(
      r.threshold == null || !roles.contains("ADMIN"),
      "Threshold adds a separate admin stage"
    );
    var label = r.label.strip();
    int version = db.queryForObject(
      "select coalesce(max(version),0) from flow_rules where label=?",
      Integer.class,
      label
    );
    require(version == r.version, "Reload the latest version");
    db.update(
      "insert into flow_rules(id,label,version,route,hours,threshold,currency,author) values(?,?,?,?,?,?,?,?)",
      UUID.randomUUID(),
      label,
      version + 1,
      r.route,
      r.hours,
      r.threshold,
      org.settings().currency(),
      me
    );
    access.log("Published approval rule version " + (version + 1));
  }

  void submit(Submission s) {
    long me = access.id();
    org.lock();
    var old = db.queryForList(
      "select owner_id,rule_id,subject,amount from flow_requests where id=?",
      s.id
    );
    if (!old.isEmpty()) {
      var row = old.getFirst();
      require(
        row.get("owner_id").equals(me) &&
          row.get("rule_id").equals(s.rule) &&
          row.get("subject").equals(s.subject) &&
          s.amount.compareTo((BigDecimal) row.get("amount")) == 0,
        "Request key unavailable"
      );
      return;
    }
    var rules = db.queryForList(LATEST + " and id=?", s.rule);
    require(!rules.isEmpty(), "Reload the latest workflow");
    var rule = rules.getFirst();
    String department = db.queryForObject(
      "select department from employees where id=?",
      String.class,
      me
    );
    db.update(
      "insert into flow_requests(id,rule_id,owner_id,subject,amount,department) values(?,?,?,?,?,?)",
      s.id,
      s.rule,
      me,
      s.subject,
      s.amount,
      department
    );
    String route = (String) rule.get("route");
    if (
      rule.get("threshold") instanceof BigDecimal limit &&
      s.amount.compareTo(limit) >= 0
    ) route += ">ADMIN";
    int stage = 0;
    for (String group : route.split(">")) {
      stage++;
      for (String role : group.split("[+]")) {
        var candidates = db.queryForList(
          "select id from employees where active and id<>? and access_role=? and (?<>'MANAGER' or department=?) order by id limit 1",
          Long.class,
          me,
          role,
          role,
          department
        );
        require(
          !candidates.isEmpty(),
          "No eligible " + role + " reviewer. Contact an administrator."
        );
        db.update(
          "insert into flow_tasks(id,request_id,stage,required_role,assignee,state) values(?,?,?,?,?,'Waiting')",
          UUID.randomUUID(),
          s.id,
          stage,
          role,
          candidates.getFirst()
        );
      }
    }
    event(s.id, me, "Submitted", "");
    activate(s.id, 1, (int) rule.get("hours"));
  }

  private void activate(UUID id, int stage, int hours) {
    db.update("update flow_requests set stage=? where id=?", stage, id);
    db.update(
      "update flow_tasks set state='Pending',due=? where request_id=? and stage=? and state='Waiting'",
      OffsetDateTime.now().plusHours(hours),
      id,
      stage
    );
    for (var task : db.queryForList(
      "select id,assignee from flow_tasks where request_id=? and stage=?",
      id,
      stage
    ))
      alerts.notifyUser(
        (long) task.get("assignee"),
        "assigned:" + task.get("id"),
        "A request is ready for your review."
      );
  }

  private void event(UUID request, long me, String action, String note) {
    db.update(
      "insert into flow_events(request_id,actor,action_name,note) values(?,?,?,?)",
      request,
      me,
      action,
      note
    );
    access.log(action + " request " + request);
  }

  private Map<String, Object> lock(UUID id) {
    var rows = db.queryForList(
      "select * from flow_requests where id=? for update",
      id
    );
    require(
      !rows.isEmpty() && "Pending".equals(rows.getFirst().get("state")),
      "Request unavailable or closed"
    );
    return rows.getFirst();
  }

  void cancel(UUID id) {
    long me = access.id();
    require(
      lock(id).get("owner_id").equals(me),
      "Only the requester can cancel"
    );
    event(id, me, "Cancelled", "");
    close(id, "Cancelled", me);
  }

  private void close(UUID id, String state, long owner) {
    db.update("update flow_requests set state=? where id=?", state, id);
    db.update(
      "update flow_tasks set state='Cancelled' where request_id=? and state in ('Pending','Waiting')",
      id
    );
    alerts.notifyUser(
      owner,
      "result:" + id,
      "Your request was " + state.toLowerCase(Locale.ROOT) + "."
    );
  }

  void decide(UUID id, UUID task, Decision d) {
    long me = access.id();
    var request = lock(id);
    long owner = (long) request.get("owner_id");
    var rows = db.queryForList(
      "select t.* from flow_tasks t join flow_requests r on r.id=t.request_id join employees e on e.id=? where t.request_id=? and t.id=? and t.state='Pending' and " +
        ELIGIBLE,
      me,
      id,
      task
    );
    require(
      me != owner && !rows.isEmpty(),
      "Task unavailable or delegation expired"
    );
    var row = rows.getFirst();
    int stage = (int) row.get("stage");
    if (d.action.equals("Delegated")) {
      require(
        row.get("substitute") == null &&
          d.delegate != null &&
          d.delegate != owner &&
          d.delegate != me &&
          d.expires != null &&
          d.expires.isAfter(OffsetDateTime.now()) &&
          d.expires.isBefore(OffsetDateTime.now().plusDays(31)),
        "Choose another eligible reviewer and an expiry within 31 days"
      );
      require(
        !db
          .queryForList(
            "select id from employees where active and id=? and access_role=? and department=?",
            d.delegate,
            row.get("required_role"),
            request.get("department")
          )
          .isEmpty(),
        "Delegate must have the same role and belong to the requesting department"
      );
      db.update(
        "update flow_tasks set substitute=?,expires=? where id=?",
        d.delegate,
        d.expires,
        task
      );
      event(
        id,
        me,
        "Delegated to #" + d.delegate + " until " + d.expires,
        d.note
      );
      alerts.notifyUser(
        d.delegate,
        "delegate:" + task,
        "A review was delegated to you."
      );
      return;
    }
    require(
      !d.action.equals("Rejected") || !d.note.isBlank(),
      "Provide a reason for rejection"
    );
    db.update("update flow_tasks set state=? where id=?", d.action, task);
    event(id, me, d.action + " · stage " + stage, d.note);
    if (d.action.equals("Rejected")) {
      close(id, d.action, owner);
      return;
    }
    Integer next = db.queryForObject(
      "select min(stage) from flow_tasks where request_id=? and state in ('Pending','Waiting')",
      Integer.class,
      id
    );
    if (next == null) close(id, "Approved", owner);
    else if (next > stage) activate(
      id,
      next,
      db.queryForObject(
        "select hours from flow_rules where id=?",
        Integer.class,
        request.get("rule_id")
      )
    );
  }

  List<Map<String, Object>> delegates(UUID task) {
    long me = access.id();
    return db.queryForList(
      """
      select d.id,d.name from flow_tasks t join flow_requests r on r.id=t.request_id
      join employees e on e.id=? join employees d on d.active and d.department=r.department and d.access_role=t.required_role
      where t.id=? and t.substitute is null and d.id<>e.id and d.id<>r.owner_id and t.state='Pending' and
      """ +
        ELIGIBLE +
        " order by d.name,d.id",
      me,
      task
    );
  }

  Map<String, Object> board() {
    long me = access.id();
    var requests = db.queryForList(
      """
      select r.id,r.subject,r.amount,r.stage,r.state,r.created,r.owner_id,f.label,f.currency,f.version,o.name,
      t.id as task,t.due,t.substitute,t.required_role
      from flow_requests r join flow_rules f on f.id=r.rule_id join employees o on o.id=r.owner_id
      join employees e on e.id=?
      left join flow_tasks t on t.request_id=r.id and t.state='Pending' and
      """ +
        ELIGIBLE +
        " where r.owner_id=? or t.id is not null or exists(select 1 from flow_events h where h.request_id=r.id and h.actor=? and h.action_name not like 'Delegated%') order by (t.id is not null) desc,(r.state='Pending') desc,r.created desc limit 100",
      me,
      me,
      me
    );
    return Map.of(
      "rules",
      db.queryForList(LATEST + " order by label"),
      "requests",
      requests
    );
  }

  List<Map<String, Object>> history(UUID id) {
    long me = access.id();
    require(
      !db
        .queryForList(
          "select r.id from flow_requests r join employees e on e.id=? where r.id=? and (r.owner_id=? or exists(select 1 from flow_events h where h.request_id=r.id and h.actor=? and h.action_name not like 'Delegated%') or exists(select 1 from flow_tasks t where t.request_id=r.id and t.state='Pending' and " +
            ELIGIBLE +
            "))",
          me,
          id,
          me,
          me
        )
        .isEmpty(),
      "Request unavailable"
    );
    return db.queryForList(
      "select h.action_name,h.note,h.created,e.name from flow_events h left join employees e on e.id=h.actor where request_id=? order by h.id",
      id
    );
  }
}
