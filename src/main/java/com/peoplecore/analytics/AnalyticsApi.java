package com.peoplecore.analytics;

import jakarta.validation.Valid;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/analytics")
record AnalyticsApi(Analytics service) {
  @GetMapping
  Map<String, Object> board() {
    return service.board();
  }

  @PostMapping
  Analytics.Snapshot generate(@Valid @RequestBody Analytics.Filter filter) {
    return service.generate(filter);
  }

  @GetMapping("/{id}")
  Analytics.Snapshot open(@PathVariable UUID id) {
    return service.read(id, false);
  }

  @PostMapping("/schedule")
  void schedule(@Valid @RequestBody Analytics.Schedule input) {
    service.schedule(input);
  }

  enum Format {
    CSV,
    XLSX,
    PRINT,
  }

  record File(@jakarta.validation.constraints.NotNull Format format) {}

  @PostMapping("/{id}/download")
  ResponseEntity<?> download(
    @PathVariable UUID id,
    @Valid @RequestBody File file
  ) throws java.io.IOException {
    var snapshot = service.read(id, true);
    var response = ResponseEntity.ok().cacheControl(CacheControl.noStore());
    if (file.format == Format.PRINT) return response.body(snapshot);
    boolean excel = file.format == Format.XLSX;
    return response
      .header(
        "Content-Disposition",
        "attachment; filename=analytics-" + id + (excel ? ".xlsx" : ".csv")
      )
      .contentType(
        MediaType.parseMediaType(
          excel
            ? "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            : "text/csv;charset=UTF-8"
        )
      )
      .body(excel ? ReportFile.excel(snapshot) : ReportFile.csv(snapshot));
  }
}
