package com.peoplecore.recruiting;

import static com.peoplecore.identity.Access.require;

import com.peoplecore.identity.Access;
import com.peoplecore.organization.Organization;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
class Hiring {

  final Access access;
  final JdbcTemplate db;
  final Organization org;
  final Exams exams;
  final com.peoplecore.onboarding.Joining joining;
  private final SecureRandom random = new SecureRandom();

  Hiring(
    Access access,
    JdbcTemplate db,
    Organization org,
    Exams exams,
    com.peoplecore.onboarding.Joining joining
  ) {
    this.joining = joining;
    this.access = access;
    this.db = db;
    this.org = org;
    this.exams = exams;
  }

  boolean hr(long id) {
    return !db
      .queryForList(
        "select id from employees where id=? and active and access_role in ('ADMIN','HR')",
        id
      )
      .isEmpty();
  }

  void staff(long id) {
    require(
      !db
        .queryForList(
          "select id from employees where id=? and active and access_role in ('ADMIN','HR','RECRUITER')",
          id
        )
        .isEmpty(),
      "Reviewer unavailable"
    );
  }

  Map<String, Object> candidate(long id, long actor) {
    var rows = db.queryForList(
      """
      select a.*, j.recruiter,j.min_rounds,j.require_pass from applications a join jobs j on j.id=a.job
      where a.id=? and (j.recruiter=? or ?) for update
      """,
      id,
      actor,
      hr(actor)
    );
    require(!rows.isEmpty(), "Application unavailable");
    return rows.getFirst();
  }

  void event(long id, Long actor, String kind, String detail) {
    db.update(
      "insert into hiring_events(applicant,actor,kind,detail) values(?,?,?,?)",
      id,
      actor,
      kind,
      detail
    );
    if (actor != null) access.log(kind + " · application #" + id);
  }

  record Job(
    @NotBlank @Size(max = 100) String title,
    @NotBlank String department,
    @NotBlank @Size(max = 100) String location,
    @Size(max = 2000) String description,
    boolean internal_only,
    Long recruiter,
    @Positive @Digits(integer = 12, fraction = 2) BigDecimal budget,
    @Min(0) @Max(10) int min_rounds,
    boolean require_pass
  ) {}

  void invite(long id, Exams.Invite input) {
    candidate(id, access.id());
    exams.invite(id, input);
  }

  void grade(long id, Exams.Grade input) {
    candidate(id, access.id());
    exams.grade(id, input);
  }

  void publish(Job j) {
    long me = access.id();
    boolean reviewer = hr(me);
    long assigned = reviewer && j.recruiter != null ? j.recruiter : me;
    staff(assigned);
    String status = j.budget != null || !reviewer ? "Pending" : "Open";
    db.update(
      "insert into jobs(title,department,location,description,internal_only,recruiter,requested_by,budget,currency,status,min_rounds,require_pass) values(?,?,?,?,?,?,?,?,?,?,?,?)",
      j.title,
      j.department,
      j.location,
      Objects.toString(j.description, ""),
      j.internal_only,
      assigned,
      me,
      j.budget,
      org.settings().currency(),
      status,
      j.min_rounds,
      j.require_pass
    );
    access.log("Created opening · " + status);
  }

  record JobAction(
    @NotNull @Pattern(regexp = "approve|reject|assign|cost") String action,
    Long recruiter,
    @PositiveOrZero @Digits(integer = 12, fraction = 2) BigDecimal cost
  ) {}

  void manage(long job, JobAction change) {
    long me = access.id();
    int updated = switch (change.action) {
      case "assign" -> {
        require(change.recruiter != null, "Choose a recruiter");
        staff(change.recruiter);
        yield db.update(
          "update jobs set recruiter=? where id=?",
          change.recruiter,
          job
        );
      }
      case "cost" -> {
        require(change.cost != null, "Enter cost");
        yield db.update(
          "update jobs set hiring_cost=?,currency=coalesce(currency,?) where id=?",
          change.cost,
          org.settings().currency(),
          job
        );
      }
      default -> db.update(
        "update jobs set status=?,approved_by=? where id=? and status='Pending' and requested_by<>?",
        change.action.equals("approve") ? "Open" : "Rejected",
        me,
        job,
        me
      );
    };
    require(updated == 1, "Request unavailable or requires another reviewer");
    access.log(change.action + " opening #" + job);
  }

  void close(long job) {
    long me = access.id();
    require(
      db.update(
        "update jobs set status='Closed' where id=? and status='Open' and (recruiter=? or ?)",
        job,
        me,
        hr(me)
      ) == 1,
      "Job unavailable"
    );
    access.log("Closed job #" + job);
  }

  List<Map<String, Object>> openings(String company) {
    access.publicCompany(company);
    return db.queryForList(
      "select id,title,department,location,status,description from jobs where status='Open' and not internal_only order by id desc"
    );
  }

  record Agency(
    @NotBlank @Size(max = 100) String name,
    @NotBlank @Email @Size(max = 150) String contact
  ) {}

  void agency(Agency input) {
    access.log("Registered recruitment agency");
    db.update(
      "insert into hiring_agencies(id,name,contact) values(?,?,?)",
      UUID.randomUUID(),
      input.name.strip(),
      input.contact
    );
  }

  void archive(UUID agency) {
    access.log("Archived recruitment agency " + agency);
    require(
      db.update(
        "update hiring_agencies set active=false where id=? and active",
        agency
      ) == 1,
      "Agency unavailable"
    );
  }

  record Applicant(
    @Positive long job,
    @NotBlank @Size(max = 100) String name,
    @NotBlank @Email @Size(max = 150) String email,
    @Size(max = 3000) String summary,
    @Size(max = 100) String source,
    UUID agency,
    boolean pool_consent
  ) {}

  private String digest(String code) {
    try {
      return HexFormat.of().formatHex(
        java.security.MessageDigest.getInstance("SHA-256").digest(
          code.getBytes(java.nio.charset.StandardCharsets.UTF_8)
        )
      );
    } catch (java.security.NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  Map<String, Object> apply(
    Applicant c,
    String company,
    boolean internal,
    boolean manual
  ) {
    Long actor = null;
    if (internal || manual) actor = access.id();
    else access.publicCompany(company);
    var jobs = db.queryForList(
      "select recruiter,internal_only,require_pass from jobs where id=? and status='Open' for update",
      c.job
    );
    require(!jobs.isEmpty(), "Position closed");
    var job = jobs.getFirst();
    require(
      manual
        ? hr(actor) || actor.equals(job.get("recruiter"))
        : job.get("internal_only").equals(internal),
      "Position unavailable"
    );
    String email = c.email.toLowerCase(Locale.ROOT);
    String source = manual
      ? Objects.toString(c.source, "Recruiter")
      : internal
        ? "Referral #" + actor
        : "Careers";
    if (
      internal &&
      db
        .queryForObject(
          "select email from employees where id=?",
          String.class,
          actor
        )
        .equals(email)
    ) source = "Internal #" + actor;
    require(manual || c.agency == null, "Agency references are staff only");
    if (c.agency != null) {
      var agencies = db.queryForList(
        "select name from hiring_agencies where id=? and active for update",
        String.class,
        c.agency
      );
      require(!agencies.isEmpty(), "Agency unavailable");
      source = agencies.getFirst();
    }
    byte[] secret = new byte[32];
    random.nextBytes(secret);
    String code =
      c.job +
      "." +
      Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
    boolean portal = !manual && (!internal || source.startsWith("Internal"));
    require(
      portal || !((boolean) job.get("require_pass")),
      "The candidate must apply directly to take the required test"
    );
    db.update(
      """
      insert into applications(job,name,email,applied_at,summary,source_name,portal_hash,valid_until,agency,pool_consent)
      values(?,?,?,current_timestamp,?,?,?,?,?,?)
      """,
      c.job,
      c.name,
      email,
      c.summary,
      source,
      portal ? digest(code) : null,
      portal ? OffsetDateTime.now().plusDays(90) : null,
      c.agency,
      portal && c.pool_consent
    );
    long id = db.queryForObject(
      "select id from applications where job=? and email=?",
      Long.class,
      c.job,
      email
    );
    event(id, actor, "Applied", source);
    return portal ? Map.of("code", code) : Map.of();
  }

  UUID evidence(
    String company,
    String code,
    org.springframework.web.multipart.MultipartFile file
  ) {
    access.publicCompany(company);
    require(code.length() <= 70, "Invalid code");
    var rows = db.queryForList(
      "select id from applications where portal_hash=? and valid_until>current_timestamp and stage='Onboarding' for update",
      Long.class,
      digest(code)
    );
    require(rows.size() == 1, "Application unavailable");
    return joining.upload(rows.getFirst(), false, file);
  }

  record Portal(
    @NotBlank @Size(max = 70) String code,
    @NotNull
    @Pattern(
      regexp = "view|start|submit|withdraw|accept|decline|focus|removeConsent|acknowledge"
    )
    String action,
    UUID plan,
    UUID test,
    @Size(max = 40) List<@NotNull @Size(max = 4000) String> answers
  ) {}

  Map<String, Object> portal(String company, Portal input) {
    access.publicCompany(company);
    var rows = db.queryForList(
      """
      select a.id,a.stage,a.interview,a.pool_consent,j.title from applications a join jobs j on j.id=a.job
      where a.portal_hash=? and a.valid_until>current_timestamp and a.stage<>'Employee Created' for update
      """,
      digest(input.code)
    );
    if (rows.size() != 1) throw new ResponseStatusException(
      HttpStatus.FORBIDDEN,
      "Invalid or expired application code"
    );
    var out = rows.getFirst();
    long id = (long) out.remove("id");
    String stage = (String) out.get("stage");
    if (input.action.equals("acknowledge")) {
      require(
        stage.equals("Onboarding") && input.plan != null,
        "No active plan"
      );
      joining.accept(id, input.plan);
    } else if (input.action.equals("removeConsent")) {
      if (
        db.update(
          "update applications set pool_consent=false where id=? and pool_consent",
          id
        ) == 1
      ) event(id, null, "Talent pool consent removed", "");
      out.put("pool_consent", false);
    } else if (!input.action.equals("view")) {
      require(
        STAGES.contains(stage) &&
          !stage.equals("Onboarding") &&
          !stage.equals("Offer Accepted"),
        "This application is closed"
      );
      switch (input.action) {
        case "withdraw" -> {
          stage = "Withdrawn";
          event(id, null, stage, "");
        }
        case "accept", "decline" -> {
          boolean accept = input.action.equals("accept");
          require(
            stage.equals("Selected") &&
              db.update(
                "update hiring_offers set outcome=? where applicant=? and outcome='Approved'",
                accept ? "Accepted" : "Declined",
                id
              ) == 1,
            "No active offer"
          );
          stage = accept ? "Offer Accepted" : "Offer Declined";
          event(id, null, stage, "");
        }
        default -> {
          require(!stage.equals("Selected"), "Assessment window closed");
          exams.act(id, input);
        }
      }
      if (!stage.equals(out.get("stage"))) {
        db.update(
          "update applications set stage=?,interview=null where id=?",
          stage,
          id
        );
        out.put("stage", stage);
        out.put("interview", null);
      }
    }
    out.put(
      "messages",
      db.queryForList(
        "select created,detail from hiring_events where applicant=? and kind='Message' order by id desc",
        id
      )
    );
    if (
      Set.of("Selected", "Offer Accepted", "Onboarding").contains(stage)
    ) out.put(
      "offers",
      db.queryForList(
        "select terms,outcome from hiring_offers where applicant=? and outcome in ('Approved','Accepted')",
        id
      )
    );
    if (stage.equals("Onboarding")) out.put("joining", joining.portal(id));
    out.put("tests", exams.list(id, false));
    out.put("serverTime", OffsetDateTime.now());
    return out;
  }

  static final List<String> STAGES = List.of(
    "Applied",
    "Under Review",
    "Shortlisted",
    "Interview",
    "Selected",
    "Offer Accepted",
    "Onboarding"
  );

  record Move(
    @NotBlank @Size(max = 30) String stage,
    LocalDateTime interview,
    @Size(max = 80) String label,
    @Size(max = 300) String panel,
    UUID round
  ) {}

  void advance(long id, Move m) {
    long me = access.id();
    var row = candidate(id, me);
    int i = STAGES.indexOf(row.get("stage"));
    require(
      i >= 0 &&
        (Set.of("Rejected", "Withdrawn").contains(m.stage) ||
          (i == 3 && m.stage.equals("Interview")) ||
          (i + 1 < STAGES.size() && STAGES.get(i + 1).equals(m.stage))),
      "Invalid stage change"
    );
    if (m.stage.equals("Selected")) {
      require(
        db.queryForObject(
          "select count(*) from interview_rounds where applicant=? and rating is not null",
          Integer.class,
          id
        ) >= (int) row.get("min_rounds"),
        "Complete the required interview scorecards first"
      );
      if ((boolean) row.get("require_pass")) require(
        db.queryForObject(
          "select count(*) from test_attempts where applicant=? and passed",
          Integer.class,
          id
        ) > 0,
        "A passing assessment is required"
      );
    }
    if (m.stage.equals("Offer Accepted")) require(
      row.get("portal_hash") == null && hr(me),
      "The applicant must accept their offer"
    );
    if (m.stage.equals("Interview")) {
      require(
        m.interview != null && m.interview.isAfter(LocalDateTime.now()),
        "Choose a future interview"
      );
      if (m.round != null) require(
        db.update(
          "update interview_rounds set scheduled=? where applicant=? and id=? and rating is null",
          m.interview,
          id,
          m.round
        ) == 1,
        "Round unavailable"
      );
      else db.update(
        "insert into interview_rounds(id,applicant,label,panel,scheduled) values(?,?,?,?,?)",
        UUID.randomUUID(),
        id,
        Objects.toString(m.label, "Interview"),
        Objects.toString(m.panel, ""),
        m.interview
      );
    }
    db.update(
      "update applications set stage=?,interview=? where id=?",
      m.stage,
      m.stage.equals("Interview") ? m.interview : null,
      id
    );
    event(
      id,
      me,
      m.stage,
      m.stage.equals("Interview") ? m.interview + " IST" : ""
    );
  }

  Map<String, Object> detail(long id) {
    long me = access.id();
    var row = candidate(id, me);
    access.log("Read hiring file #" + id);
    return Map.of(
      "summary",
      Objects.toString(row.get("summary"), ""),
      "events",
      db.queryForList(
        "select h.kind,h.detail,h.created,e.name from hiring_events h left join employees e on e.id=h.actor where applicant=? order by h.id desc limit 100",
        id
      ),
      "rounds",
      db.queryForList(
        "select id,label,panel,scheduled,rating,feedback from interview_rounds where applicant=? order by scheduled desc",
        id
      ),
      "offers",
      db.queryForList(
        "select terms,outcome,author from hiring_offers where applicant=?",
        id
      ),
      "tests",
      exams.list(id, true)
    );
  }

  record Update(
    @NotNull
    @Pattern(
      regexp = "Message|Note|Verification|Scorecard|Offer|Approve|Reject"
    )
    String kind,
    @NotBlank @Size(max = 3000) String text,
    UUID round,
    @Min(1) @Max(5) Integer rating,
    boolean verified
  ) {}

  void update(long id, Update u) {
    long me = access.id();
    var row = candidate(id, me);
    require(STAGES.contains(row.get("stage")), "Application closed");
    require(
      u.kind.equals("Offer") || u.text.length() <= 1000,
      "Use up to 1,000 characters"
    );
    String note = u.text;
    switch (u.kind) {
      case "Message" -> require(
        row.get("portal_hash") != null,
        "Portal unavailable"
      );
      case "Verification" -> {
        require(
          hr(me) &&
            Set.of("Pending", "Cleared", "Review required").contains(u.text),
          "Verification unavailable"
        );
        db.update(
          "update applications set verification=? where id=?",
          u.text,
          id
        );
      }
      case "Scorecard" -> require(
        u.rating != null &&
          db.update(
            "update interview_rounds set feedback=?,rating=?,reviewer=? where id=? and applicant=? and rating is null",
            u.text,
            u.rating,
            me,
            u.round,
            id
          ) == 1,
        "Scorecard unavailable"
      );
      case "Offer" -> {
        require(
          row.get("stage").equals("Selected") && row.get("portal_hash") != null,
          "Select a portal candidate first"
        );
        db.update(
          "insert into hiring_offers(applicant,author,terms) values(?,?,?)",
          id,
          me,
          u.text
        );
        note = "Submitted for review";
      }
      case "Approve", "Reject" -> {
        require(
          u.kind.equals("Reject") || u.verified,
          "Confirm that you verified applicant identity and control of the portal code"
        );
        require(
          hr(me) &&
            row.get("stage").equals("Selected") &&
            db.update(
              "update hiring_offers set outcome=?,reviewer=? where applicant=? and outcome='Pending' and author<>?",
              u.kind.equals("Approve") ? "Approved" : "Rejected",
              me,
              id,
              me
            ) == 1,
          "Another HR reviewer is required"
        );
      }
    }
    event(
      id,
      me,
      u.kind,
      u.kind.equals("Approve") ? "Identity and portal control confirmed" : note
    );
  }
}
