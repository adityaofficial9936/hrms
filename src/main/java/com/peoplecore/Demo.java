package com.peoplecore;

import java.time.*;
import org.springframework.jdbc.core.JdbcTemplate;

class Demo {

  static void seed(JdbcTemplate db) {
    String[] teams = {
      "Engineering",
      "Design",
      "Marketing",
      "Sales",
      "Operations",
    };
    String[] titles = {
      "Software Engineer",
      "Product Designer",
      "Marketing Lead",
      "Account Executive",
      "Operations Analyst",
    };
    for (int j = 0; j < 5; j++) {
      db.update("insert into departments(name) values(?)", teams[j]);
      db.update(
        "insert into jobs(title,department,location) values(?,?,?)",
        titles[j],
        teams[j],
        j % 2 == 0 ? "Bengaluru" : "Remote"
      );
    }
    LocalDate today = LocalDate.now();
    String[] first =
      "Priya Arjun Sneha Rohan Ananya Dev Ishaan Aisha Karan Neha Aarav Maya Nikhil Sarah Sam Zoya".split(
        " "
      );
    String[] last =
      "Sharma Patel Kapoor Singh Rao Thomas Khan Gupta Shah Mehta Bose Verma Das Menon Joshi Nair".split(
        " "
      );
    for (int i = 0; i < 127; i++) {
      int j = i % 10 < 4 ? 0 : i % 10 < 6 ? 1 : i % 10 < 8 ? 2 : (i % 10) - 5;
      db.update(
        "insert into employees(name,email,department,title,joined,access_role,password_hash) values(?,?,?,?,?,'EMPLOYEE','!')",
        first[i % 16] + " " + last[(i + i / 16) % 16],
        "member" + i + "@example.test",
        teams[j],
        titles[j],
        today.minusDays(i * 4)
      );
      for (int d = 0; d < 35; d++) {
        var day = today.minusDays(d);
        if (
          i * 4 < d ||
          i >= new int[] { 115, 109, 120, 99, 112, 87, 78 }[d % 7] - d / 4
        ) continue;
        db.update(
          "insert into attendance(employee,work_day,arrival,departure) values(?,?,?,?)",
          i + 2,
          day,
          day.atTime(i % 9 == 0 ? 10 : 9, i % 55),
          d == 0 ? null : day.atTime(18, i % 55)
        );
      }
      if (i < 8) db.update(
        "insert into leaves(employee,kind,starts,ends,days,reason) values(?,?,?,?,1,'Personal time')",
        i + 2,
        i % 2 == 0 ? "Casual" : "Earned",
        today.plusDays(7 + i * 7),
        today.plusDays(7 + i * 7)
      );
    }
    for (int i = 0; i < 18; i++) db.update(
      "insert into applications(job,name,email,stage,interview) values(?,?,?,?,?)",
      (i % 5) + 1,
      first[(i + 7) % 16] + " " + last[(i + 10) % 16],
      "applicant" + i + "@example.test",
      i < 4 ? "Interview" : "Applied",
      i < 4 ? today.atTime(10 + 2 * i, 30) : null
    );
  }
}
