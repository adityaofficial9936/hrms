package com.peoplecore.time;

import jakarta.validation.Valid;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/leaves")
class TimeOffice {

  final LeaveService service;

  TimeOffice(LeaveService service) {
    this.service = service;
  }

  @GetMapping
  Map<String, Object> account() {
    return service.account();
  }

  @PostMapping
  void request(@Valid @RequestBody LeaveService.Request input) {
    service.request(input);
  }

  @PostMapping("/policies")
  void publish(@Valid @RequestBody LeaveService.Rule input) {
    service.publish(input);
  }

  @PostMapping("/credits")
  void credit(@Valid @RequestBody LeaveService.Credit input) {
    service.credit(input);
  }

  @PostMapping("/{id}/delegate")
  void delegate(
    @PathVariable long id,
    @Valid @RequestBody LeaveService.Delegate input
  ) {
    service.delegate(id, input);
  }

  @PatchMapping("/{id}/{decision}")
  void decide(@PathVariable long id, @PathVariable String decision) {
    service.decide(id, decision);
  }
}
