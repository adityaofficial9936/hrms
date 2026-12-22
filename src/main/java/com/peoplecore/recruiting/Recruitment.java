package com.peoplecore.recruiting;

import jakarta.validation.Valid;
import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
class Recruitment {

  static final String HIRING = "hasAnyRole('ADMIN','HR','RECRUITER')";
  final Hiring service;
  final Exams exams;

  Recruitment(Hiring service, Exams exams) {
    this.service = service;
    this.exams = exams;
  }

  @GetMapping("/careers")
  List<Map<String, Object>> openings(
    @RequestParam(required = false) String company
  ) {
    return service.openings(company);
  }

  @PostMapping("/careers")
  Map<String, Object> apply(
    @Valid @RequestBody Hiring.Applicant c,
    @RequestParam(required = false) String company
  ) {
    return service.apply(c, company, false, false);
  }

  @PostMapping("/careers/documents")
  UUID evidence(
    @RequestParam(required = false) String company,
    @RequestHeader("X-Application-Code") String code,
    @RequestPart("file") org.springframework.web.multipart.MultipartFile file
  ) {
    return service.evidence(company, code, file);
  }

  @PostMapping("/careers/portal")
  Map<String, Object> portal(
    @Valid @RequestBody Hiring.Portal input,
    @RequestParam(required = false) String company
  ) {
    return service.portal(company, input);
  }

  @PostMapping("/internal-jobs")
  Map<String, Object> internal(@Valid @RequestBody Hiring.Applicant c) {
    return service.apply(c, null, true, false);
  }

  @PostMapping("/jobs")
  @PreAuthorize(HIRING)
  void publish(@Valid @RequestBody Hiring.Job j) {
    service.publish(j);
  }

  @PostMapping("/jobs/{id}/manage")
  @PreAuthorize("hasAnyRole('ADMIN','HR')")
  void manage(
    @PathVariable long id,
    @Valid @RequestBody Hiring.JobAction input
  ) {
    service.manage(id, input);
  }

  @PostMapping("/jobs/{id}/close")
  @PreAuthorize(HIRING)
  void close(@PathVariable long id) {
    service.close(id);
  }

  @PostMapping("/jobs/agencies")
  @PreAuthorize("hasAnyRole('ADMIN','HR')")
  void agency(@Valid @RequestBody Hiring.Agency input) {
    service.agency(input);
  }

  @PostMapping("/jobs/agencies/{id}/archive")
  @PreAuthorize("hasAnyRole('ADMIN','HR')")
  void archive(@PathVariable UUID id) {
    service.archive(id);
  }

  @PostMapping("/applications/manual")
  @PreAuthorize(HIRING)
  void manual(@Valid @RequestBody Hiring.Applicant c) {
    service.apply(c, null, false, true);
  }

  @PatchMapping("/applications/{id}/status")
  @PreAuthorize(HIRING)
  void advance(@PathVariable long id, @Valid @RequestBody Hiring.Move m) {
    service.advance(id, m);
  }

  @GetMapping("/applications/{id}")
  @PreAuthorize(HIRING)
  Map<String, Object> detail(@PathVariable long id) {
    return service.detail(id);
  }

  @PostMapping("/applications/{id}/events")
  @PreAuthorize(HIRING)
  void update(@PathVariable long id, @Valid @RequestBody Hiring.Update input) {
    service.update(id, input);
  }

  @PostMapping("/applications/tests")
  @PreAuthorize(HIRING)
  UUID create(@Valid @RequestBody Exams.Assessment input) {
    return exams.create(input);
  }

  @PostMapping("/applications/{id}/invite")
  @PreAuthorize(HIRING)
  void invite(@PathVariable long id, @Valid @RequestBody Exams.Invite input) {
    service.invite(id, input);
  }

  @PostMapping("/applications/{id}/grade")
  @PreAuthorize(HIRING)
  void grade(@PathVariable long id, @Valid @RequestBody Exams.Grade input) {
    service.grade(id, input);
  }
}
