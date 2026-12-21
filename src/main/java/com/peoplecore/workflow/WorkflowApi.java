package com.peoplecore.workflow;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
class WorkflowApi {

  final Approvals approvals;
  final Notifications alerts;

  WorkflowApi(Approvals approvals, Notifications alerts) {
    this.approvals = approvals;
    this.alerts = alerts;
  }

  @GetMapping("/approvals")
  Map<String, Object> board() {
    return approvals.board();
  }

  @PostMapping("/approvals/rules")
  @PreAuthorize("hasRole('ADMIN')")
  void publish(@RequestBody @Valid Approvals.Rule rule) {
    approvals.publish(rule);
  }

  @PostMapping("/approvals")
  void submit(@RequestBody @Valid Approvals.Submission request) {
    approvals.submit(request);
  }

  @PostMapping("/approvals/{id}/cancel")
  void cancel(@PathVariable UUID id) {
    approvals.cancel(id);
  }

  @GetMapping("/approvals/{id}/history")
  List<Map<String, Object>> history(@PathVariable UUID id) {
    return approvals.history(id);
  }

  @PostMapping("/approvals/{id}/tasks/{task}")
  void decide(
    @PathVariable UUID id,
    @PathVariable UUID task,
    @RequestBody @Valid Approvals.Decision decision
  ) {
    approvals.decide(id, task, decision);
  }

  @GetMapping("/approvals/tasks/{task}/delegates")
  List<Map<String, Object>> delegates(@PathVariable UUID task) {
    return approvals.delegates(task);
  }

  @GetMapping("/notifications/unread")
  Map<String, Long> unread() {
    return alerts.unread();
  }

  @GetMapping("/notifications")
  Map<String, Object> inbox() {
    return alerts.inbox();
  }

  @PostMapping("/notifications/{id}/read")
  void read(@PathVariable UUID id) {
    alerts.read(id);
  }

  record Preference(@NotNull Boolean email) {}

  @PostMapping("/notifications/preferences")
  void preference(@RequestBody @Valid Preference body) {
    alerts.preference(body.email);
  }

  record Announcement(
    @NotNull UUID id,
    @NotBlank @Size(max = 500) String message,
    OffsetDateTime at
  ) {}

  @PostMapping("/notifications/announce")
  @PreAuthorize("hasRole('ADMIN')")
  void announce(@RequestBody @Valid Announcement body) {
    alerts.announce(body.id, body.message, body.at);
  }

  @GetMapping("/notifications/deliveries")
  @PreAuthorize("hasRole('ADMIN')")
  List<Map<String, Object>> deliveries() {
    return alerts.deliveries();
  }
}
