package com.peoplecore.payroll;

import jakarta.validation.Valid;
import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/payroll")
@PreAuthorize("hasAnyRole('ADMIN','HR')")
class PayrollApi {

  private final PayOffice office;

  PayrollApi(PayOffice office) {
    this.office = office;
  }

  @GetMapping("/office")
  Map<String, Object> board() {
    return office.board();
  }

  @PostMapping("/rules")
  void propose(@Valid @RequestBody RuleEvidence input) {
    office.propose(input);
  }

  @PostMapping("/rules/{id}/coverage")
  List<UUID> coverage(
    @PathVariable UUID id,
    @Valid @RequestBody PayOffice.Month input
  ) {
    return office.coverage(id, input);
  }

  @PostMapping("/structures")
  void assign(@Valid @RequestBody PayOffice.Assignment input) {
    office.assign(input);
  }

  @PostMapping("/checks")
  void check(@Valid @RequestBody PayOffice.Review input) {
    office.check(input);
  }

  @PostMapping("/adjustments")
  void change(@Valid @RequestBody PayOffice.Change input) {
    office.change(input);
  }

  @PostMapping("/adjustments/{id}/reverse")
  void reverse(
    @PathVariable UUID id,
    @Valid @RequestBody PayOffice.Month input
  ) {
    office.reverse(id, input);
  }

  @PostMapping("/preview")
  PayOffice.Quote preview(@Valid @RequestBody PayOffice.Month input) {
    return office.preview(input);
  }

  @PostMapping("/snapshots")
  PayOffice.Preview save(@Valid @RequestBody PayOffice.Save input) {
    return office.save(input);
  }

  @GetMapping("/snapshots/{id}")
  PayOffice.Preview read(@PathVariable UUID id) {
    return office.read(id);
  }
}
