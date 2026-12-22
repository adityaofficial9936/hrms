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
class Assets {

  private final Operations o;
  private final JdbcTemplate db;

  Assets(Operations o) {
    this.o = o;
    db = o.db;
  }

  record Item(
    @NotBlank @Size(max = 50) @Pattern(regexp = "[a-zA-Z0-9._/-]+") String tag,
    @NotBlank @Size(max = 60) String category,
    @NotBlank @Size(max = 100) String name,
    LocalDate warranty,
    @NotBlank @Size(max = 250) String condition
  ) {}

  enum Action {
    Assign,
    Transfer,
    Return,
    Acknowledge,
    Maintain,
    Restore,
    Lost,
    Damaged,
  }

  record Change(
    @NotNull Action action,
    @Positive int revision,
    @Positive Long employee,
    @Size(max = 250) String condition
  ) {}

  Map<String, Object> board() {
    long actor = o.access.id();
    boolean staff = o.staff(actor);
    return Map.of(
      "staff",
      staff,
      "today",
      o.today(),
      "items",
      db.queryForList(
        """
        select a.id,a.tag,a.category,a.name,a.warranty,a.holder,e.name as custodian,a.condition_note,a.state,a.acknowledged,a.revision
        from assets a left join employees e on e.id=a.holder where ? or a.holder=? order by a.tag
        """,
        staff,
        actor
      ),
      "events",
      staff
        ? db.queryForList(
            """
            select h.asset,h.action_name,h.recorded,h.revision,h.condition_note,e.name as custodian,m.name as actor
            from asset_events h join employees m on m.id=h.actor left join employees e on e.id=h.holder order by h.revision desc
            """
          )
        : List.of()
    );
  }

  private void event(UUID id, long actor, String action) {
    db.update(
      "insert into asset_events(id,asset,revision,actor,holder,action_name,condition_note) select ?,id,revision,?,holder,?,condition_note from assets where id=?",
      UUID.randomUUID(),
      actor,
      action,
      id
    );
    o.access.log("Asset " + action + " " + id);
  }

  UUID register(Item i) {
    long actor = o.write("people.write");
    UUID id = UUID.randomUUID();
    db.update(
      "insert into assets(id,tag,category,name,warranty,condition_note) values(?,?,?,?,?,?)",
      id,
      i.tag.toUpperCase(Locale.ROOT),
      i.category.strip(),
      i.name.strip(),
      i.warranty,
      i.condition.strip()
    );
    event(id, actor, "Register");
    return id;
  }

  void change(UUID id, Change c) {
    long actor = o.write(null);
    var rows = db.queryForList(
      "select state,revision,holder,condition_note,acknowledged from assets where id=? for update",
      id
    );
    o.allow(!rows.isEmpty());
    var item = rows.getFirst();
    Long holder = (Long) item.get("holder"),
      next = holder;
    String state = (String) item.get("state");
    boolean ack = c.action == Action.Acknowledge,
      incident = c.action == Action.Lost || c.action == Action.Damaged;
    o.allow(
      ack
        ? Objects.equals(holder, actor)
        : o.staff(actor) || (incident && Objects.equals(holder, actor))
    );
    require(
      c.revision == (int) item.get("revision"),
      "Asset changed. Refresh inventory"
    );
    require(
      ack || (c.condition != null && !c.condition.isBlank()),
      "Describe the condition"
    );
    String note = ack
      ? (String) item.get("condition_note")
      : c.condition.strip();
    boolean issued = state.equals("Issued"),
      available = state.equals("Available");
    switch (c.action) {
      case Assign, Transfer -> {
        require(
          (c.action == Action.Assign ? available : issued) &&
            c.employee != null &&
            !Objects.equals(holder, c.employee),
          "Select a different custodian for an eligible asset"
        );
        o.active(c.employee);
        next = c.employee;
        state = "Issued";
      }
      case Return -> {
        require(issued, "Return issued items only");
        next = null;
        state = "Available";
      }
      case Acknowledge -> require(
        issued && !((boolean) item.get("acknowledged")),
        "Acknowledgement unavailable"
      );
      case Maintain -> {
        require(
          available || state.equals("Damaged"),
          "Return the asset or record damage first"
        );
        state = "Maintenance";
        next = null;
      }
      case Restore -> {
        require(
          Set.of("Lost", "Damaged", "Maintenance").contains(state),
          "No open issue"
        );
        next = null;
        state = "Available";
      }
      case Lost, Damaged -> {
        require(issued || available, "Issue already recorded");
        state = c.action.name();
      }
    }
    db.update(
      "update assets set state=?,holder=?,acknowledged=?,condition_note=?,revision=revision+1 where id=?",
      state,
      next,
      ack,
      note,
      id
    );
    event(id, actor, c.action.name());
    if (next != null && !Objects.equals(holder, next)) o.notices.notifyUser(
      next,
      "asset:" + id + ":" + c.revision,
      "Please acknowledge your assigned equipment."
    );
  }
}
