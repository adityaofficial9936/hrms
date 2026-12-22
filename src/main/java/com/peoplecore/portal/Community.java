package com.peoplecore.portal;

import static com.peoplecore.identity.Access.require;

import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class Community {

  private final Portal p;
  private final JdbcTemplate db;

  Community(Portal p) {
    this.p = p;
    db = p.jdbc();
  }

  enum Kind {
    Announcement,
    Recognition,
    Event,
    Guide,
  }

  enum Format {
    Poll,
    Survey,
  }

  enum Choice {
    Positive,
    Neutral,
    Negative,
  }

  record Post(
    @NotNull UUID id,
    @NotNull Kind kind,
    @NotBlank @Size(max = 120) String title,
    @NotBlank @Size(max = 2000) String body,
    LocalDate eventDay,
    @Positive Long recipient
  ) {}

  record Question(
    @NotNull UUID id,
    @NotNull Format kind,
    @NotBlank @Size(max = 240) String question
  ) {}

  record Vote(@NotNull Choice choice) {}

  private boolean publisher(long actor) {
    return p.allowed(actor, "community.publish", "HR", "ADMIN");
  }

  private static final int MINIMUM = 5;

  Map<String, Object> board() {
    long actor = p.actor();
    var polls = db.queryForList(
      """
      select q.id,q.kind,q.question,q.closed,q.author,q.created,q.positive_count,q.neutral_count,q.negative_count,
      exists(select 1 from participation v where v.poll=q.id and v.employee=?) as answered
      from pulse_polls q order by q.created desc
      """,
      actor
    );
    for (var row : polls) {
      int yes = (int) row.remove("positive_count"),
        neutral = (int) row.remove("neutral_count"),
        no = (int) row.remove("negative_count");
      if ((boolean) row.get("closed") && yes + neutral + no >= MINIMUM) row.put(
        "results",
        Map.of("positive", yes, "neutral", neutral, "negative", no)
      );
    }
    return Map.of(
      "publish",
      publisher(actor),
      "minimum",
      MINIMUM,
      "today",
      p.today(),
      "directory",
      p.directory(),
      "polls",
      polls,
      "posts",
      db.queryForList(
        """
        select c.id,c.kind,c.title,c.body,c.created,c.event_day,e.name as author,r.name as recipient
        from community_posts c join employees e on e.id=c.author left join employees r on r.id=c.recipient order by c.created desc
        """
      )
    );
  }

  void post(Post t) {
    long actor = p.write();
    if (t.kind == Kind.Recognition) {
      p.allow(
        t.recipient != null &&
          t.recipient != actor &&
          p.exists("select 1 from employees where id=? and active", t.recipient)
      );
    } else p.allow(publisher(actor) && t.recipient == null);
    require(
      t.kind == Kind.Event
        ? t.eventDay != null && !t.eventDay.isBefore(p.today())
        : t.eventDay == null,
      "Check the event date"
    );
    db.update(
      "insert into community_posts(id,author,recipient,kind,title,body,event_day) values(?,?,?,?,?,?,?)",
      t.id,
      actor,
      t.recipient,
      t.kind.name(),
      t.title.strip(),
      t.body.strip(),
      t.eventDay
    );
    if (t.recipient != null) p.inform(
      t.recipient,
      "recognition:" + t.id,
      "A colleague recognized you in Community."
    );
    p.log("Published community post " + t.id);
  }

  void poll(Question q) {
    long actor = p.write();
    p.allow(publisher(actor));
    db.update(
      "insert into pulse_polls(id,author,question,kind) values(?,?,?,?)",
      q.id,
      actor,
      q.question.strip(),
      q.kind.name()
    );
    p.log("Published question " + q.id);
  }

  void vote(UUID poll, Vote v) {
    long actor = p.write();
    require(
      p.exists("select 1 from pulse_polls where id=? and not closed", poll),
      "Question unavailable"
    );
    require(
      !p.exists(
        "select 1 from participation where poll=? and employee=?",
        poll,
        actor
      ),
      "Already answered"
    );
    db.update(
      "insert into participation(id,poll,employee) values(?,?,?)",
      UUID.randomUUID(),
      poll,
      actor
    );
    require(
      db.update(
        "update pulse_polls set positive_count=positive_count+?,neutral_count=neutral_count+?,negative_count=negative_count+? where id=? and not closed",
        v.choice == Choice.Positive ? 1 : 0,
        v.choice == Choice.Neutral ? 1 : 0,
        v.choice == Choice.Negative ? 1 : 0,
        poll
      ) == 1,
      "Question closed"
    );
  }

  void close(UUID id) {
    long actor = p.write();
    p.allow(publisher(actor));
    require(
      db.update(
        "update pulse_polls set closed=true where id=? and author=? and not closed",
        id,
        actor
      ) == 1,
      "Only the author can close an open question"
    );
    p.log("Closed question " + id);
  }
}
