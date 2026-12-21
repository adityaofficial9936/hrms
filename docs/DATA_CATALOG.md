# **5. Complete database architecture**

Design the database by business domain.

| Domain         | Required tables                                                                                                  |
| -------------- | ---------------------------------------------------------------------------------------------------------------- |
| SaaS           | tenants, plans, subscriptions, invoices, payments, feature_flags, tenant_usage                                   |
| Identity       | users, memberships, roles, permissions, user_roles, role_permissions, sessions, refresh_tokens, mfa_credentials  |
| Organization   | organizations, legal_entities, branches, departments, designations, cost_centers, job_grades                     |
| Employees      | employees, employee_profiles, emergency_contacts, employee_documents, employment_history, employee_skills        |
| Recruitment    | job_requisitions, job_openings, candidates, applications, application_status_history, referrals, offers          |
| Interviews     | interviews, interview_panels, interview_feedback, interview_scorecards                                           |
| Assessments    | assessments, questions, question_options, assessment_attempts, answers, evaluations                              |
| Onboarding     | onboarding_templates, onboarding_tasks, onboarding_records, document_verifications                               |
| Attendance     | attendance_events, attendance_sessions, attendance_daily_summary, attendance_corrections                         |
| Shifts         | shifts, shift_assignments, rosters, shift_swap_requests                                                          |
| Leave          | leave_types, leave_policies, leave_balances, leave_ledger, leave_requests                                        |
| Calendar       | holiday_calendars, holidays, calendar_events                                                                     |
| Payroll        | salary_components, salary_structures, salary_assignments, payroll_periods, payroll_runs, payroll_items, payslips |
| Compliance     | statutory_rules, tax_declarations, contribution_records, compliance_reports                                      |
| Performance    | review_cycles, goals, kpis, reviews, ratings, feedback, improvement_plans                                        |
| Learning       | courses, lessons, enrollments, training_assessments, certificates                                                |
| Expenses       | expense_categories, expense_claims, expense_items, reimbursements                                                |
| Projects       | clients, projects, project_members, tasks, timesheets, timesheet_entries                                         |
| Assets         | asset_categories, assets, asset_assignments, maintenance_records                                                 |
| Documents      | documents, document_versions, document_templates, document_access_logs                                           |
| Helpdesk       | tickets, ticket_comments, ticket_attachments, ticket_escalations                                                 |
| Engagement     | announcements, surveys, survey_questions, survey_responses, recognitions                                         |
| Offboarding    | resignations, exit_interviews, clearance_tasks, settlements                                                      |
| Workflows      | workflow_definitions, workflow_versions, workflow_instances, approval_tasks, approval_actions                    |
| Notifications  | notifications, notification_templates, preferences, delivery_attempts                                            |
| Benefits       | benefit_plans, benefit_enrollments, dependents                                                                   |
| Planning       | positions, headcount_plans, staffing_budgets, succession_plans                                                   |
| Integrations   | integrations, api_keys, webhooks, webhook_deliveries                                                             |
| Infrastructure | outbox_events, idempotency_keys, scheduled_jobs, audit_logs, import_jobs, export_jobs                            |

### **Mandatory database rules**

Every tenant-owned table should have an appropriate combination of:

```
id UUID PRIMARY KEY,
tenant_id UUID NOT NULL,
created_at TIMESTAMPTZ NOT NULL,
updated_at TIMESTAMPTZ NOT NULL,
created_by UUID,
updated_by UUID,
version BIGINT NOT NULL DEFAULT 0
```

This is a common field template, not a requirement to add every field to immutable events or join tables.

Codex must implement tenant-scoped unique constraints, tenant-safe foreign keys, appropriate indexes, optimistic locking, database migrations, financial data integrity and PostgreSQL row-level security where appropriate.

Use UTC for stored timestamps, organization time zones for business calculations, and `BigDecimal` for money.

Avoid using Hibernate automatic schema updates in production. Use Flyway migrations and schema validation.
