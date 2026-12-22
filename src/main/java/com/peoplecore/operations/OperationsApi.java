package com.peoplecore.operations;

import jakarta.validation.Valid;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
record OperationsApi(Expenses expenses, Projects projects, Assets assets) {
  @GetMapping("/expenses")
  Map<String, Object> expensesBoard() {
    return expenses.board();
  }

  @PostMapping("/expenses/categories")
  UUID expensesCategory(@Valid @RequestBody Expenses.Category input) {
    return expenses.category(input);
  }

  @PostMapping("/expenses/claims")
  UUID expensesClaim(@Valid @RequestBody Expenses.Claim input) {
    return expenses.claim(input);
  }

  @PostMapping("/expenses/{id}/review")
  void expensesDecision(
    @PathVariable UUID id,
    @Valid @RequestBody Expenses.Decision input
  ) {
    expenses.decide(id, input);
  }

  @PostMapping("/expenses/{id}/payments")
  void expensesPayment(
    @PathVariable UUID id,
    @Valid @RequestBody Expenses.Payment input
  ) {
    expenses.pay(id, input);
  }

  @GetMapping("/projects")
  Map<String, Object> projectsBoard() {
    return projects.board();
  }

  @PostMapping("/projects/clients")
  UUID projectsClient(@Valid @RequestBody Projects.Client input) {
    return projects.client(input);
  }

  @PostMapping("/projects/create")
  UUID projectsProject(@Valid @RequestBody Projects.Project input) {
    return projects.project(input);
  }

  @PostMapping("/projects/members")
  void projectsMember(@Valid @RequestBody Projects.Member input) {
    projects.member(input);
  }

  @PostMapping("/projects/tasks")
  UUID projectsTask(@Valid @RequestBody Projects.Task input) {
    return projects.task(input);
  }

  @PostMapping("/projects/entries")
  UUID projectsWork(@Valid @RequestBody Projects.Work input) {
    return projects.work(input);
  }

  @PostMapping("/projects/entries/{id}")
  void projectsChange(
    @PathVariable UUID id,
    @Valid @RequestBody Projects.Change input
  ) {
    projects.change(id, input);
  }

  @GetMapping("/assets")
  Map<String, Object> assetsBoard() {
    return assets.board();
  }

  @PostMapping("/assets/register")
  UUID assetsItem(@Valid @RequestBody Assets.Item input) {
    return assets.register(input);
  }

  @PostMapping("/assets/{id}")
  void assetsChange(
    @PathVariable UUID id,
    @Valid @RequestBody Assets.Change input
  ) {
    assets.change(id, input);
  }
}
