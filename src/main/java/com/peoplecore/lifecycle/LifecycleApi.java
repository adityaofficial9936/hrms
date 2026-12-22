package com.peoplecore.lifecycle;

import jakarta.validation.Valid;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
record LifecycleApi(Lifecycle service) {
  @GetMapping("/exits")
  Map<String, Object> exits() {
    return service.exits();
  }

  @PostMapping("/exits")
  UUID request(@Valid @RequestBody Lifecycle.Request input) {
    return service.request(input);
  }

  @PostMapping("/exits/{id}")
  void step(@PathVariable UUID id, @Valid @RequestBody Lifecycle.Step input) {
    service.step(id, input);
  }

  @GetMapping("/benefits")
  Map<String, Object> benefits() {
    return service.benefits();
  }

  @PostMapping("/benefits")
  UUID plan(@Valid @RequestBody Lifecycle.Plan input) {
    return service.plan(input);
  }

  @PostMapping("/benefits/{id}/enroll")
  void enroll(
    @PathVariable UUID id,
    @Valid @RequestBody Lifecycle.Election input
  ) {
    service.enroll(id, input);
  }

  @GetMapping("/planning")
  Map<String, Object> planning() {
    return service.planning();
  }

  @PostMapping("/planning")
  UUID target(@Valid @RequestBody Lifecycle.Target input) {
    return service.target(input);
  }

  @PostMapping("/planning/{id}/succession")
  void nominate(
    @PathVariable UUID id,
    @Valid @RequestBody Lifecycle.Nomination input
  ) {
    service.nominate(id, input);
  }
}
