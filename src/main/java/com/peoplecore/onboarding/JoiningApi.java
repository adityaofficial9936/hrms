package com.peoplecore.onboarding;

import jakarta.validation.Valid;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/onboarding")
class JoiningApi {

  private final Joining joining;

  JoiningApi(Joining joining) {
    this.joining = joining;
  }

  @GetMapping
  Map<String, Object> list() {
    return joining.board();
  }

  @PostMapping("/templates")
  UUID template(@RequestBody @Valid Joining.Template input) {
    return joining.template(input);
  }

  @PostMapping("/plans")
  UUID start(@RequestBody @Valid Joining.Setup input) {
    return joining.start(input);
  }

  @PostMapping("/tasks/{task}")
  void complete(@PathVariable UUID task) {
    joining.complete(task);
  }

  @PostMapping("/plans/{plan}/witness")
  void witness(@PathVariable UUID plan) {
    joining.witness(plan);
  }

  @PostMapping("/{applicant}/documents")
  UUID evidence(
    @PathVariable long applicant,
    @RequestPart("file") MultipartFile file
  ) {
    return joining.upload(applicant, true, file);
  }
}
