package com.peoplecore.documents;

import static com.peoplecore.identity.Access.require;

import com.peoplecore.identity.Access;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional
public class Documents {

  private final Access access;
  private final JdbcTemplate db;
  private final FileInspection inspection;
  private final PrivateStorage storage;
  private static final String FIELDS =
    "id,family,revision,employee,applicant,title,category,extension,state,expires,retain_until,created,author,reviewer";
  private static final Set<String> KINDS = Set.of(
    "Personal",
    "Policy",
    "Contract",
    "Offer letter",
    "Experience letter",
    "Relieving letter",
    "Salary certificate",
    "Appointment letter",
    "Template",
    "Joining evidence",
    "Agreement receipt"
  );

  private final com.peoplecore.platform.Entitlements limits;

  Documents(
    com.peoplecore.platform.Entitlements limits,
    Access access,
    JdbcTemplate db,
    FileInspection inspection,
    PrivateStorage storage
  ) {
    this.limits = limits;
    this.access = access;
    this.db = db;
    this.inspection = inspection;
    this.storage = storage;
  }

  private boolean staff(long me) {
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

  public record Metadata(
    @NotBlank @Size(max = 120) String title,
    @NotBlank String category,
    Long employee,
    UUID previous,
    LocalDate expires,
    LocalDate retain_until
  ) {}

  private void log(UUID id, Long actor, String action) {
    db.update(
      "insert into document_events(document_id,actor,action_name) values(?,?,?)",
      id,
      actor,
      action
    );
  }

  private Map<String, Object> item(UUID id) {
    var rows = db.queryForList(
      "select " + FIELDS + " from private_documents where id=? for update",
      id
    );
    require(rows.size() == 1, "Document unavailable");
    return rows.getFirst();
  }

  public List<Map<String, Object>> list() {
    long me = access.id();
    return db.queryForList(
      "select " +
        FIELDS +
        " from private_documents where ? or ((employee=? or category='Policy') and state='Approved') or (author=? and employee=?) order by created desc limit 200",
      staff(me),
      me,
      me,
      me
    );
  }

  public List<Map<String, Object>> history(UUID id) {
    long me = access.id();
    var doc = item(id);
    require(
      staff(me) || Objects.equals(me, doc.get("employee")),
      "Document unavailable"
    );
    return db.queryForList(
      "select actor,action_name,created from document_events where document_id=? order by id desc limit 100",
      id
    );
  }

  public UUID upload(Metadata meta, MultipartFile file) {
    long me = access.id();
    boolean hr = staff(me);
    require(
      KINDS.contains(meta.category) &&
        !Set.of("Joining evidence", "Agreement receipt").contains(
          meta.category
        ),
      "Invalid category"
    );
    require(
      hr ||
        (Objects.equals(meta.employee, me) &&
          meta.category.equals("Personal") &&
          meta.retain_until == null),
      "Restricted document category"
    );
    require(
      (meta.category.equals("Policy") || meta.category.equals("Template")) ==
        (meta.employee == null),
      "Choose the document owner"
    );
    if (meta.employee != null) require(
      !db
        .queryForList("select id from employees where id=?", meta.employee)
        .isEmpty(),
      "Employee unavailable"
    );
    var checked = FileInspection.validate(file);
    return save(
      meta,
      me,
      null,
      checked.extension(),
      checked.data(),
      inspection.scan(checked.data())
    );
  }

  private UUID save(
    Metadata meta,
    Long actor,
    Long applicant,
    String ext,
    byte[] bytes,
    String status
  ) {
    UUID id = UUID.randomUUID(),
      family = id;
    int revision = 1;
    if (meta.previous != null) {
      var previous = item(meta.previous);
      family = (UUID) previous.get("family");
      revision = (int) previous.get("revision") + 1;
      require(
        Objects.equals(meta.employee, previous.get("employee")) &&
          Objects.equals(applicant, previous.get("applicant")) &&
          meta.category.equals(previous.get("category")) &&
          !previous.get("state").equals("Archived"),
        "Wrong document owner or category"
      );
      require(
        db.queryForObject(
          "select max(revision) from private_documents where family=?",
          Integer.class,
          family
        ) ==
          revision - 1,
        "Refresh the latest revision"
      );
    }
    require(
      meta.expires == null || !meta.expires.isBefore(LocalDate.now()),
      "Expiry is in the past"
    );
    limits.file();
    String key = storage.store(id, bytes);
    db.update(
      """
      insert into private_documents(id,family,revision,employee,applicant,category,title,author,extension,digest,object_key,payload,state,expires,retain_until)
      values(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
      """,
      id,
      family,
      revision,
      meta.employee,
      applicant,
      meta.category,
      meta.title,
      actor,
      ext,
      PrivateStorage.digest(bytes),
      key,
      key == null ? bytes : null,
      status,
      meta.expires,
      meta.retain_until
    );
    log(id, actor, status);
    return id;
  }

  public record Letter(
    @NotBlank @Size(max = 120) String title,
    @NotBlank String category,
    Long employee,
    @NotBlank @Size(max = 6000) String body,
    UUID previous
  ) {}

  public UUID generate(Letter letter) {
    long me = access.id();
    require(
      staff(me) &&
        KINDS.contains(letter.category) &&
        !Set.of("Personal", "Joining evidence", "Agreement receipt").contains(
          letter.category
        ),
      "HR only"
    );
    boolean general = Set.of("Policy", "Template").contains(letter.category);
    require(
      general == (letter.employee == null) &&
        FileInspection.validText(letter.body),
      "Check owner and text"
    );
    String text = letter.body;
    if (!general) {
      var owners = db.queryForList(
        "select name,title,department from employees where id=?",
        letter.employee
      );
      require(owners.size() == 1, "Employee unavailable");
      for (var pair : owners.getFirst().entrySet())
        text = text.replace(
          "{{" + pair.getKey() + "}}",
          pair.getValue().toString()
        );
    }
    return save(
      new Metadata(
        letter.title,
        letter.category,
        letter.employee,
        letter.previous,
        null,
        null
      ),
      me,
      null,
      "txt",
      text.getBytes(java.nio.charset.StandardCharsets.UTF_8),
      "Review"
    );
  }

  public UUID evidence(
    long applicant,
    Long actor,
    String title,
    MultipartFile file
  ) {
    require(
      db.queryForObject(
        "select count(*) from private_documents where applicant=? and category='Joining evidence'",
        Integer.class,
        applicant
      ) < 10,
      "Evidence upload limit reached"
    );
    var data = FileInspection.validate(file);
    return save(
      new Metadata(title, "Joining evidence", null, null, null, null),
      actor,
      applicant,
      data.extension(),
      data.data(),
      inspection.scan(data.data())
    );
  }

  public void receipt(
    long applicant,
    long employee,
    long actor,
    String content
  ) {
    save(
      new Metadata(
        "Joining agreement and policy",
        "Agreement receipt",
        employee,
        null,
        null,
        null
      ),
      actor,
      applicant,
      "txt",
      content.getBytes(java.nio.charset.StandardCharsets.UTF_8),
      "Approved"
    );
    db.update(
      "update private_documents set employee=? where applicant=? and state='Approved' and employee is null",
      employee,
      applicant
    );
  }

  public void decision(UUID id, String action) {
    long me = access.id();
    require(staff(me), "HR only");
    var doc = item(id);
    String state = (String) doc.get("state");
    String next = switch (action) {
      case "rescan" -> {
        require(state.equals("Quarantined"), "File already inspected");
        yield inspection.scan(storage.read(id));
      }
      case "approve", "reject" -> {
        require(
          state.equals("Review") &&
            !Objects.equals(doc.get("author"), me) &&
            !Objects.equals(doc.get("employee"), me),
          "Requires independent review after scanning"
        );
        yield action.equals("approve") ? "Approved" : "Rejected";
      }
      case "archive" -> {
        require(
          Set.of("Approved", "Rejected", "Blocked").contains(state) &&
            doc.get("applicant") == null,
          "Document cannot be archived"
        );
        require(
          db.queryForObject(
            "select count(*) from private_documents where id=? and retain_until>current_date",
            Integer.class,
            id
          ) == 0,
          "Retention hold active"
        );
        yield "Archived";
      }
      default -> throw new org.springframework.web.server.ResponseStatusException(
        org.springframework.http.HttpStatus.BAD_REQUEST,
        "Invalid action"
      );
    };
    db.update(
      "update private_documents set state=?,reviewer=case when ? then ? else reviewer end where id=?",
      next,
      action.equals("approve") || action.equals("reject"),
      me,
      id
    );
    log(id, me, next);
  }

  public record Download(String extension, byte[] data) {}

  public Download download(UUID id) {
    long me = access.id();
    var doc = item(id);
    boolean hr = staff(me);
    boolean owner =
      Objects.equals(doc.get("employee"), me) ||
      doc.get("category").equals("Policy");
    require(
      (doc.get("state").equals("Approved") && (owner || hr)) ||
        (hr && doc.get("state").equals("Review")),
      "Document unavailable or quarantined"
    );
    require(
      db.queryForObject(
        "select count(*) from private_documents where id=? and expires<current_date",
        Integer.class,
        id
      ) == 0,
      "Document expired"
    );
    byte[] bytes = storage.read(id);
    log(id, me, "Downloaded");
    return new Download((String) doc.get("extension"), bytes);
  }
}
