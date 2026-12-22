package com.peoplecore.analytics;

import java.math.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class Metrics {

  private final NamedParameterJdbcTemplate db;

  Metrics(NamedParameterJdbcTemplate db) {
    this.db = db;
  }

  record Line(
    String section,
    String metric,
    String label,
    BigDecimal value,
    String unit
  ) {}

  private static class Result extends ArrayList<Line> {

    void add(String group, String name, String label, Number n, String unit) {
      add(
        new Line(
          group,
          name,
          label,
          n == null ? null : new BigDecimal(n.toString()),
          unit
        )
      );
    }

    void count(String group, String name, Number n) {
      add(group, name, "", n, "count");
    }

    void rate(String group, String name, long n, long d) {
      add(
        group,
        name,
        "",
        d == 0
          ? null
          : BigDecimal.valueOf(n)
              .multiply(BigDecimal.valueOf(100))
              .divide(BigDecimal.valueOf(d), 2, RoundingMode.HALF_UP),
        "%"
      );
    }
  }

  private static final String COHORT = """
  with cohort as (
  select e.id,e.joined,e.department,x.last_day
  from employees e left join departures x on x.employee=e.id and x.cutoff is not null
  where (e.active or x.cutoff is not null) and e.joined<=:to
  and (x.last_day is null or x.last_day>=:from)
  """;

  List<Line> calculate(Analytics.Filter f, ZoneId zone, boolean payroll) {
    var args = new HashMap<String, Object>();
    args.put("from", f.start());
    args.put("to", f.end());
    args.put("lower", f.start().atStartOfDay(zone).toOffsetDateTime());
    args.put(
      "upper",
      f.end().plusDays(1).atStartOfDay(zone).toOffsetDateTime()
    );
    args.put("department", f.department());
    args.put("office", f.office());
    String dept = f.department() == null ? "" : " and e.department=:department";
    String base =
      COHORT +
      dept +
      (f.office() == null ? "" : " and e.office=:office") +
      ") ";
    Result out = new Result();
    long opening = 0,
      closing = 0,
      retained = 0,
      exits = 0;
    var groups = new TreeMap<String, Integer>();
    var months = new TreeMap<YearMonth, Integer>();
    for (
      var month = YearMonth.from(f.start());
      !month.isAfter(YearMonth.from(f.end()));
      month = month.plusMonths(1)
    ) months.put(month, 0);
    for (var row : db.queryForList(
      base + "select joined,department,last_day from cohort",
      args
    )) {
      boolean present = ((java.sql.Date) row.get("joined"))
        .toLocalDate()
        .isBefore(f.start());
      var last = (java.sql.Date) row.get("last_day");
      if (present) opening++;
      if (last != null && !last.toLocalDate().isAfter(f.end())) {
        exits++;
        months.merge(YearMonth.from(last.toLocalDate()), 1, Integer::sum);
      } else {
        closing++;
        if (present) retained++;
        groups.merge((String) row.get("department"), 1, Integer::sum);
      }
    }
    out.count("People", "Closing headcount", closing);
    out.count("People", "Opening headcount", opening);
    out.count("People", "Departures", exits);
    out.rate("People", "Turnover", 2 * exits, opening + closing);
    out.rate("People", "Retention", retained, opening);
    groups.forEach((k, v) -> out.add("People", "Department", k, v, "people"));
    months.forEach((k, v) ->
      out.add("People", "Attrition", k.toString(), v, "exits")
    );
    var time = db.queryForMap(
      base +
        """
        select count(*) as planned,count(a.employee) as attended from
        (select distinct r.employee,r.work_day from roster r join cohort e on e.id=r.employee where r.work_day between :from and :to
        and r.work_day>=e.joined and (e.last_day is null or r.work_day<=e.last_day)) s
        left join attendance a on a.employee=s.employee and a.work_day=s.work_day
        """,
      args
    );
    long planned = ((Number) time.get("planned")).longValue(),
      attended = ((Number) time.get("attended")).longValue();
    out.rate("Time", "Attendance", attended, planned);
    out.add("Time", "Rostered days", "", planned, "days");
    out.add("Time", "Missing attendance", "", planned - attended, "days");
    out.add(
      "Time",
      "Overtime",
      "",
      db.queryForObject(
        base +
          "select coalesce(sum(a.extra_min),0) from attendance a join cohort e on e.id=a.employee where a.work_day between :from and :to",
        args,
        Long.class
      ),
      "minutes"
    );
    out.add(
      "Time",
      "Approved leave",
      "",
      db.queryForObject(
        base +
          "select coalesce(sum(coalesce(l.duration_minutes,l.days*480)),0) from leaves l join cohort e on e.id=l.employee where l.status='Approved' and l.starts between :from and :to",
        args,
        Long.class
      ),
      "minutes"
    );
    var work = db.queryForMap(
      base +
        "select coalesce(sum(w.minutes),0) as total,coalesce(sum(case when w.billable then w.minutes else 0 end),0) as billed from work_entries w join cohort e on e.id=w.employee where w.state='Approved' and w.worked between :from and :to",
      args
    );
    long total = ((Number) work.get("total")).longValue(),
      billable = ((Number) work.get("billed")).longValue();
    out.rate("Time", "Billable utilization", billable, total);
    out.add("Time", "Approved project time", "", total, "minutes");
    var training = db.queryForMap(
      base +
        "select count(*) as assigned,count(case when t.completed<:upper then 1 end) as finished from enrollments t join cohort e on e.id=t.learner where t.due between :from and :to",
      args
    );
    out.rate(
      "Development",
      "Training completion",
      ((Number) training.get("finished")).longValue(),
      ((Number) training.get("assigned")).longValue()
    );
    out.count("Development", "Courses due", (Number) training.get("assigned"));
    for (var r : db.queryForList(
      base +
        "select a.result,c.scale_max,count(*) as n from appraisals a join cohort e on e.id=a.employee join review_cycles c on c.id=a.cycle_id where a.published_at>=:lower and a.published_at<:upper group by a.result,c.scale_max order by c.scale_max,a.result",
      args
    ))
      out.add(
        "Development",
        "Published ratings",
        r.get("result") + " / " + r.get("scale_max"),
        (Number) r.get("n"),
        "reviews"
      );
    for (var r : db.queryForList(
      base +
        "select t.currency,sum(c.amount) as claimed,sum(c.approved) as approved,sum(c.paid) as paid from claims c join expense_types t on t.id=c.category join cohort e on e.id=c.employee where c.incurred between :from and :to group by t.currency order by t.currency",
      args
    )) {
      for (String k : List.of("claimed", "approved", "paid"))
        out.add(
          "Expenses",
          "Expenses " + k,
          "",
          r.get(k) == null ? 0 : (Number) r.get(k),
          (String) r.get("currency")
        );
    }
    if (payroll) {
      args.put("first", YearMonth.from(f.start()).toString());
      args.put("last", YearMonth.from(f.end()).toString());
      out.add(
        "Payroll",
        "Simulated gross",
        "",
        db.queryForObject(
          base +
            "select coalesce(sum(p.basic+p.allowances),0) from payroll p join cohort e on e.id=p.employee where p.period between :first and :last",
          args,
          BigDecimal.class
        ),
        "INR"
      );
    }
    if (f.office() == null) {
      long accepted = 0,
        decided = 0,
        hires = 0,
        seconds = 0;
      var stages = new TreeMap<String, Integer>();
      for (var r : db.query(
        "select a.stage,a.applied_at,a.hired_at,h.outcome from applications a join jobs e on e.id=a.job left join hiring_offers h on h.applicant=a.id where a.applied_at>=:lower and a.applied_at<:upper" +
          dept,
        args,
        (rs, i) ->
          new Applicant(
            rs.getString(1),
            rs.getObject(2, OffsetDateTime.class),
            rs.getObject(3, OffsetDateTime.class),
            rs.getString(4)
          )
      )) {
        stages.merge(r.stage, 1, Integer::sum);
        if ("Accepted".equals(r.outcome)) {
          accepted++;
          decided++;
        } else if ("Declined".equals(r.outcome)) decided++;
        if (r.hired != null && !r.hired.isBefore(r.applied)) {
          hires++;
          seconds += Duration.between(r.applied, r.hired).getSeconds();
        }
      }
      stages.forEach((k, v) ->
        out.add("Hiring", "Current stage", k, v, "applicants")
      );
      out.count("Hiring", "Decided offers", decided);
      out.rate("Hiring", "Offer acceptance", accepted, decided);
      out.add(
        "Hiring",
        "Mean time to hire",
        "",
        hires == 0
          ? null
          : BigDecimal.valueOf(seconds).divide(
              BigDecimal.valueOf(86400 * hires),
              2,
              RoundingMode.HALF_UP
            ),
        "days"
      );
    }
    return out;
  }

  private record Applicant(
    String stage,
    OffsetDateTime applied,
    OffsetDateTime hired,
    String outcome
  ) {}
}
