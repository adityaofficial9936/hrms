package com.peoplecore.integration;

import jakarta.validation.Valid;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/integrations")
record ProbeApi(Probes probes) {
  @GetMapping
  Map<String, Object> board() {
    return probes.board();
  }

  @PostMapping("/probes")
  UUID enqueue(@Valid @RequestBody Probes.Request input) {
    return probes.enqueue(input);
  }

  @PostMapping("/probes/{id}/review")
  void review(@PathVariable UUID id, @Valid @RequestBody Probes.Review input) {
    probes.review(id, input);
  }

  @PostMapping("/receipt")
  void receipt(
    @RequestHeader("X-Company") String company,
    @RequestHeader("X-Time") String time,
    @RequestHeader("X-Signature") String signature,
    @RequestHeader("X-Probe") String id
  ) {
    probes.receipt(company, time, signature, id);
  }

  @PostMapping("/keys")
  org.springframework.http.ResponseEntity<Probes.Issued> issue(
    @Valid @RequestBody Probes.KeyInput input
  ) {
    return org.springframework.http.ResponseEntity.ok()
      .cacheControl(org.springframework.http.CacheControl.noStore())
      .body(probes.issue(input));
  }

  @PostMapping("/keys/{id}/revoke")
  void revoke(@PathVariable UUID id) {
    probes.revoke(id);
  }

  @GetMapping("/status")
  Map<String, Object> status(
    @RequestHeader(value = "X-Company", defaultValue = "") String company,
    @RequestHeader(value = "X-Status-Key", defaultValue = "") String key
  ) {
    return probes.status(company, key);
  }
}
