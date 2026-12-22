package com.peoplecore.development;

import jakarta.validation.Valid;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
class DevelopmentApi {

  private final Learning learning;
  private final Performance performance;

  DevelopmentApi(Performance performance, Learning learning) {
    this.learning = learning;
    this.performance = performance;
  }

  @GetMapping("/performance")
  Map<String, Object> reviews() {
    return performance.board();
  }

  @PostMapping("/performance/cycles")
  UUID cycle(@Valid @RequestBody Performance.Cycle input) {
    return performance.create(input);
  }

  @PostMapping("/performance/cycles/{id}/assign")
  UUID assign(
    @PathVariable UUID id,
    @Valid @RequestBody Performance.Assignment input
  ) {
    return performance.assign(id, input);
  }

  @PostMapping("/performance/cycles/{id}/close")
  void close(@PathVariable UUID id) {
    performance.close(id);
  }

  @PostMapping("/performance/{id}/goals")
  void goal(@PathVariable UUID id, @Valid @RequestBody Performance.Goal input) {
    performance.goal(id, input);
  }

  @PostMapping("/performance/{id}/goals/{goal}")
  void progress(
    @PathVariable UUID id,
    @PathVariable UUID goal,
    @Valid @RequestBody Performance.Progress input
  ) {
    performance.progress(id, goal, input);
  }

  @PostMapping("/performance/{id}/rate")
  void rate(
    @PathVariable UUID id,
    @Valid @RequestBody Performance.Rating input
  ) {
    performance.rate(id, input);
  }

  @PostMapping("/performance/{id}/publish")
  void publish(
    @PathVariable UUID id,
    @Valid @RequestBody Performance.Result input
  ) {
    performance.publish(id, input);
  }

  @GetMapping("/learning")
  Map<String, Object> learning() {
    return learning.board();
  }

  @PostMapping("/learning/courses")
  UUID course(@Valid @RequestBody Learning.Course input) {
    return learning.publish(input);
  }

  @PostMapping("/learning/courses/{id}/assign")
  void enroll(
    @PathVariable UUID id,
    @Valid @RequestBody Learning.Assign input
  ) {
    learning.assign(id, input);
  }

  @PostMapping("/learning/{id}/start")
  void start(@PathVariable UUID id) {
    learning.start(id);
  }

  @PostMapping("/learning/{id}/complete")
  Learning.Outcome complete(
    @PathVariable UUID id,
    @Valid @RequestBody Learning.Answer input
  ) {
    return learning.complete(id, input);
  }

  @PostMapping("/learning/{id}/feedback")
  void feedback(
    @PathVariable UUID id,
    @Valid @RequestBody Learning.Feedback input
  ) {
    learning.feedback(id, input);
  }
}
