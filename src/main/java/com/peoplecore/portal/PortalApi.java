package com.peoplecore.portal;

import jakarta.validation.Valid;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
record PortalApi(Portal portal, Helpdesk support, Community community) {
  @GetMapping("/self-service")
  Map<String, Object> personal() {
    return portal.personal();
  }

  @GetMapping("/team")
  Map<String, Object> team() {
    return portal.team();
  }

  @GetMapping("/helpdesk")
  Map<String, Object> tickets() {
    return support.board();
  }

  @PostMapping("/helpdesk")
  UUID create(@Valid @RequestBody Helpdesk.Ticket input) {
    return support.open(input);
  }

  @PostMapping("/helpdesk/{id}")
  void update(
    @PathVariable UUID id,
    @Valid @RequestBody Helpdesk.Update input
  ) {
    support.update(id, input);
  }

  @GetMapping("/community")
  Map<String, Object> feed() {
    return community.board();
  }

  @PostMapping("/community/posts")
  void post(@Valid @RequestBody Community.Post input) {
    community.post(input);
  }

  @PostMapping("/community/polls")
  void poll(@Valid @RequestBody Community.Question input) {
    community.poll(input);
  }

  @PostMapping("/community/polls/{id}/vote")
  void vote(@PathVariable UUID id, @Valid @RequestBody Community.Vote input) {
    community.vote(id, input);
  }

  @PostMapping("/community/polls/{id}/close")
  void close(@PathVariable UUID id) {
    community.close(id);
  }
}
