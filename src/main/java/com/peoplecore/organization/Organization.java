package com.peoplecore.organization;

import static com.peoplecore.identity.Access.require;

import com.peoplecore.identity.Access;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@Service
public class Organization {

  final JdbcTemplate db;
  final Access access;

  Organization(JdbcTemplate db, Access access) {
    this.db = db;
    this.access = access;
  }

  // Every company is provisioned with People. Serialize structural changes per company.
  public void lock() {
    db.queryForObject(
      "select name from departments where name='People' for update",
      String.class
    );
  }

  public record Settings(
    @NotBlank @Size(max = 100) String display_name,
    @NotBlank String zone,
    @NotBlank String currency,
    @Min(1) @Max(12) int fiscal_start,
    @NotEmpty List<@NotNull @Min(1) @Max(7) Integer> working_days,
    @NotNull @Pattern(regexp = "[A-Z][A-Z0-9]{1,11}") String prefix
  ) {}

  public Settings settings() {
    var result = db.query("select * from organization_settings", (rs, i) ->
      new Settings(
        rs.getString("display_name"),
        rs.getString("zone"),
        rs.getString("currency"),
        rs.getInt("fiscal_start"),
        Arrays.stream(rs.getString("working_days").split(","))
          .map(Integer::valueOf)
          .toList(),
        rs.getString("prefix")
      )
    );
    return result.isEmpty()
      ? new Settings(
          access.shared() ? access.grant().slug() : "PeopleCore",
          "Asia/Kolkata",
          "INR",
          4,
          List.of(1, 2, 3, 4, 5),
          "EMP"
        )
      : result.getFirst();
  }

  public List<Map<String, Object>> items() {
    return db.queryForList(
      "select id,kind,name,details from org_items order by kind,name"
    );
  }

  @Transactional
  public void configure(Settings s) {
    access.log("Updated organization settings");
    lock();
    require(
      ZoneId.getAvailableZoneIds().contains(s.zone),
      "Choose a recognized time zone"
    );
    require(
      Currency.getAvailableCurrencies()
        .stream()
        .anyMatch(c -> c.getCurrencyCode().equals(s.currency)),
      "Use an ISO currency code"
    );
    String days = String.join(
      ",",
      s.working_days.stream().distinct().sorted().map(String::valueOf).toList()
    );
    if (
      db.update(
        "update organization_settings set display_name=?,zone=?,currency=?,fiscal_start=?,working_days=?,prefix=? where singleton=1",
        s.display_name.trim(),
        s.zone,
        s.currency,
        s.fiscal_start,
        days,
        s.prefix
      ) == 0
    ) db.update(
      "insert into organization_settings(display_name,zone,currency,fiscal_start,working_days,prefix) values(?,?,?,?,?,?)",
      s.display_name.trim(),
      s.zone,
      s.currency,
      s.fiscal_start,
      days,
      s.prefix
    );
  }

  public record Item(
    @NotNull
    @Pattern(
      regexp = "Office|Legal entity|Grade|Business unit|Cost center|Designation|Policy|Holiday|Custom field"
    )
    String kind,
    @NotBlank @Size(max = 100) String name,
    @NotNull @Size(max = 1600) String details
  ) {}

  @Transactional
  public void save(Item item) {
    access.log("Updated organization " + item.kind);
    lock();
    String name = item.name.trim();
    if (item.kind.equals("Holiday")) {
      try {
        LocalDate.parse(item.details);
      } catch (DateTimeException e) {
        require(false, "Use an ISO holiday date");
      }
    }
    if (
      db.update(
        "update org_items set details=? where name=? and kind=?",
        item.details,
        name,
        item.kind
      ) == 0
    ) db.update(
      "insert into org_items(kind,name,details) values(?,?,?)",
      item.kind,
      name,
      item.details
    );
  }

  public record Department(
    @NotBlank @Size(max = 80) String name,
    @Size(max = 80) String parent
  ) {}

  @Transactional
  public void department(Department item, boolean create) {
    access.log("Updated department " + item.name);
    lock();
    String name = item.name.trim();
    var parents = new HashMap<String, String>();
    db.query("select name,parent_name from departments", rs -> {
      parents.put(rs.getString(1), rs.getString(2));
    });
    String parent =
      item.parent == null || item.parent.isBlank() ? null : item.parent;
    require(
      parent == null || parents.containsKey(parent),
      "Unknown parent department"
    );
    Set<String> seen = new HashSet<>(Set.of(name));
    for (String p = parent; p != null; p = parents.get(p)) require(
      seen.add(p),
      "Department cycle detected"
    );
    if (create) db.update(
      "insert into departments(name,parent_name) values(?,?)",
      name,
      parent
    );
    else require(
      db.update(
        "update departments set parent_name=? where name=?",
        parent,
        name
      ) == 1,
      "Unknown department"
    );
  }
}

@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasRole('ADMIN')")
class OrganizationApi {

  final Organization service;

  OrganizationApi(Organization service) {
    this.service = service;
  }

  @PostMapping("/organization/settings")
  void configure(@RequestBody @Valid Organization.Settings settings) {
    service.configure(settings);
  }

  @PostMapping("/organization/items")
  void item(@RequestBody @Valid Organization.Item item) {
    service.save(item);
  }

  @PostMapping("/departments")
  void create(@RequestBody @Valid Organization.Department item) {
    service.department(item, true);
  }

  @PatchMapping("/departments")
  void edit(@RequestBody @Valid Organization.Department item) {
    service.department(item, false);
  }
}
