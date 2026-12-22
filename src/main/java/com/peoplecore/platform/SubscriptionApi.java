package com.peoplecore.platform;

import jakarta.validation.Valid;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/subscription")
record SubscriptionApi(SubscriptionService service) {
  @GetMapping
  Map<String, Object> board() {
    return service.board();
  }

  @PostMapping("/trial")
  void trial() {
    service.trial();
  }

  @PostMapping("/invoices")
  UUID invoice(@Valid @RequestBody SubscriptionService.Quote input) {
    return service.invoice(input);
  }

  @PostMapping("/invoices/{id}/void")
  void cancel(@PathVariable UUID id) {
    service.cancel(id);
  }

  @PostMapping("/invoices/{id}/payments")
  void pay(
    @PathVariable UUID id,
    @Valid @RequestBody SubscriptionService.Payment input
  ) {
    service.pay(id, input);
  }

  @PostMapping("/features")
  void flag(@Valid @RequestBody SubscriptionService.Flag input) {
    service.flag(input);
  }

  @PostMapping("/support")
  UUID grant(@Valid @RequestBody SubscriptionService.Ticket input) {
    return service.grant(input);
  }

  @PostMapping("/support/{id}/revoke")
  void revoke(@PathVariable UUID id) {
    service.revoke(id);
  }

  @PostMapping("/support/{id}/usage")
  Entitlements.Usage read(@PathVariable UUID id) {
    return service.read(id);
  }

  @PostMapping("/support/{id}/resolve")
  void resolve(
    @PathVariable UUID id,
    @Valid @RequestBody SubscriptionService.Resolution input
  ) {
    service.resolve(id, input);
  }
}
