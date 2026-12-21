# PeopleCore product requirements

India-first B2B HR software for independent employers. One person may hold different roles at two employers. Switching workspaces must replace permissions, navigation, data and cached results together. A suspended employer cannot continue writes using old credentials.

## Journeys that define release scope

1. An owner provisions a company, chooses a locale and policy set, invites administrators and configures delegated authority. Billing restrictions preserve authorized retrieval of historical records under an approved closure policy.
2. A recruiter opens a budgeted position. A candidate applies, completes an assessment and accepts an approved offer. HR verifies documents and converts exactly once. Failed conversion leaves the candidate eligible to retry.
3. An employee works across midnight, requests a correction and takes leave. A delegated manager resolves the requests. Payroll uses the approved policy versions and locked inputs for that period.
4. Finance compares a preview with signed reference results. An independent approver finalizes it. Later corrections produce adjustments. A separating employee returns assets and loses access on the approved effective date.
5. An auditor reproduces the decision trail within an explicit grant. An unrelated company sees no data, counts or file links from that trail.

The following sections preserve the supplied scope. [The matrix](../FEATURE_MATRIX.md) assigns work and test IDs. The [implementation plan](../IMPLEMENTATION_PLAN.md) controls sequencing. The current pilot remains limited to synthetic data.

# **1. Product specifications**

| Specification         | Decision                                          |
| --------------------- | ------------------------------------------------- |
| Product name          | PeopleCore HRMS                                   |
| Product category      | Enterprise HRMS SaaS                              |
| Business model        | B2B subscription-based software                   |
| Target customers      | Startups, SMEs and enterprises                    |
| Architecture          | Multi-tenant modular monolith                     |
| Backend               | Java 21 + Spring Boot                             |
| Frontend              | React.js + TypeScript                             |
| Database              | PostgreSQL                                        |
| Cache                 | Redis                                             |
| Initial target market | India                                             |
| International support | Configurable currencies, languages and time zones |
| User interfaces       | Responsive web application and PWA                |
| Deployment            | Docker-based cloud deployment                     |
| API architecture      | Versioned REST APIs                               |
| Design                | Premium enterprise SaaS interface                 |

Multi-tenancy is particularly important. Multiple companies should be able to register and operate independently using the same platform, without accessing each other's data.

Logical data isolation between companies, even when infrastructure is shared.

# **2. Complete production-ready feature list**

The following is the target product scope, organized into 32 functional modules. Some modules are essential for launch, while others are necessary for a mature enterprise offering.

## **Module 01 — SaaS platform administration**

- Super admin dashboard.
- Company registration and tenant provisioning.
- Company approval, suspension and reactivation.
- Subscription plan management.
- Free trial management.
- Feature-based subscription restrictions.
- Employee-count-based billing.
- Subscription upgrades and downgrades.
- Payment gateway integration.
- Subscription invoices and payment history.
- Tenant-specific storage and usage limits.
- Feature flags.
- Custom branding and company logos.
- Custom subdomain support.
- Platform-wide announcements.
- System health monitoring.
- Customer support ticket management.
- Controlled, audited support access.
- Tenant data export and account closure.

## **Module 02 — Authentication and access management**

- Secure login.
- Invitation-based registration.
- Email verification.
- Forgot and reset password.
- Multi-factor authentication.
- JWT access and refresh tokens.
- Refresh-token rotation.
- Session and device management.
- Logout from all devices.
- Login attempt restrictions.
- Account lockout policies.
- Configurable password policies.
- Single sign-on using OIDC or SAML.
- Role-based access control.
- Permission-based access control.
- Resource-level authorization.
- Custom roles.
- Temporary permission delegation.
- Authentication audit history.
- Employee account deactivation.

### **Supported user roles**

| Role                 | Responsibility                            |
| -------------------- | ----------------------------------------- |
| Platform Super Admin | Manages the complete SaaS platform        |
| Organization Owner   | Controls company account and subscription |
| Company Admin        | Manages organization configuration        |
| HR Admin             | Controls HR operations                    |
| HR Executive         | Manages employee workflows                |
| Recruiter            | Manages hiring and assessments            |
| Finance Manager      | Manages payroll and financial approvals   |
| Department Manager   | Manages department employees              |
| Team Leader          | Manages team activities                   |
| Employee             | Uses employee self-service                |
| Candidate            | Uses recruitment portal                   |
| Auditor              | Restricted read-only access               |
| Custom Role          | Organization-defined permissions          |

## **Module 03 — Organization management**

- Multiple companies and legal entities.
- Branch and office management.
- Department and subdepartment management.
- Designation management.
- Job grades and employee levels.
- Business units.
- Cost centers.
- Reporting hierarchy.
- Interactive organization chart.
- Multiple office locations.
- Company policies.
- Financial year configuration.
- Working week configuration.
- Time zone and currency configuration.
- Employee ID generation rules.
- Company branding.
- Holiday calendars.
- Organization-specific custom fields.

## **Module 04 — Employee information management (HRIS)**

- Centralized employee directory.
- Personal and professional profiles.
- Emergency contacts.
- Educational qualifications.
- Previous employment history.
- Employee skills.
- Employment contracts.
- Employee document management.
- Bank account information with restricted access.
- Employee identification records.
- Permanent, temporary, contractual and intern employee types.
- Employee lifecycle status.
- Probation tracking.
- Confirmation letters.
- Promotions and transfers.
- Department changes.
- Reporting manager changes.
- Salary revision history.
- Bulk employee import using CSV or Excel.
- Employee data export.
- Advanced search and filtering.
- Employee profile change approval.
- Complete employee activity history.

## **Module 05 — Recruitment and applicant tracking system**

- Manpower requisitions.
- Hiring budget approvals.
- Job opening creation.
- Public careers website.
- Internal job postings.
- Candidate registration.
- Resume upload.
- Job applications.
- Employee referrals.
- Recruitment agency management.
- Candidate talent pool.
- Duplicate application detection.
- Recruiter assignment.
- Candidate shortlisting.
- Custom recruitment pipelines.
- Interview scheduling and rescheduling.
- Multiple interview rounds.
- Interview panel management.
- Interview scorecards.
- Candidate feedback.
- Candidate communication history.
- Background verification tracking.
- Offer approval workflow.
- Offer letter generation.
- Offer acceptance and rejection.
- Recruitment analytics.
- Time-to-hire and cost-per-hire reports.
- Candidate-to-employee conversion.

## **Module 06 — Assessment management**

- Assessment creation.
- Question banks.
- MCQ assessments.
- Subjective assessments.
- Coding assessments.
- Aptitude tests.
- Section-wise assessments.
- Configurable time limits.
- Randomized question order.
- Automatic MCQ evaluation.
- Manual subjective and coding evaluation.
- Passing criteria.
- Negative marking configuration.
- Assessment attempt restrictions.
- Assessment submission history.
- Evaluator assignment.
- Candidate assessment reports.
- Assessment integrity event logging.

Any automatic code execution must run in an isolated sandbox, never directly inside the primary Spring Boot application.

## **Module 07 — Employee onboarding**

- Preboarding portal.
- Digital offer acceptance.
- Document collection.
- Document verification.
- Employment agreement acceptance.
- Electronic signature provider integration.
- Onboarding task templates.
- Department-specific onboarding checklists.
- HR and IT task assignments.
- Equipment allocation.
- Employee account provisioning.
- Induction scheduling.
- Policy acknowledgement.
- Buddy assignment.
- Onboarding progress tracking.
- Probation reminders.
- Transactional candidate-to-employee conversion.

## **Module 08 — Attendance management**

- Web check-in and check-out.
- Mobile-friendly attendance.
- Office IP-based attendance.
- Configurable Wi-Fi or network validation.
- GPS-based attendance with appropriate employee notice.
- Geofencing.
- QR-based attendance.
- Biometric device integration.
- Manual attendance entry.
- Multiple daily attendance sessions.
- Break tracking.
- Working hours calculation.
- Late arrival tracking.
- Early departure tracking.
- Overtime calculation.
- Half-day and full-day policies.
- Attendance regularization.
- Missed punch correction.
- Manager approval workflow.
- Remote work attendance.
- Overnight shift support.
- Attendance locking after payroll cutoff.
- Attendance history and reports.

## **Module 09 — Shift and roster management**

- Fixed shifts.
- Rotational shifts.
- Flexible shifts.
- Night shifts.
- Split shifts.
- Weekly and monthly rosters.
- Employee shift assignment.
- Bulk shift allocation.
- Shift swapping.
- Shift change requests.
- Manager approvals.
- Grace periods.
- Break policies.
- Weekly off configuration.
- Shift conflict detection.
- Shift reminders.
- Overtime rules.

## **Module 10 — Leave management**

- Configurable leave types.
- Casual leave.
- Sick leave.
- Earned leave.
- Maternity and paternity leave.
- Compensatory leave.
- Unpaid leave.
- Half-day leave.
- Hourly leave.
- Leave accrual.
- Leave allocation.
- Carry-forward policies.
- Leave encashment.
- Leave expiration.
- Probation-specific leave rules.
- Holiday and weekend handling.
- Sandwich leave policies.
- Leave application and cancellation.
- Multi-level approvals.
- Approval delegation.
- Team leave calendar.
- Leave balance ledger.
- Leave history.
- Concurrent approval protection.
- Negative balance restrictions.

## **Module 11 — Holiday and calendar management**

- National and regional holidays.
- Branch-specific holiday calendars.
- Optional and restricted holidays.
- Recurring company events.
- Employee birthdays.
- Work anniversaries.
- Interview calendar.
- Team availability calendar.
- Google Calendar and Outlook integration.
- Calendar export.

## **Module 12 — Payroll management**

- Employee salary structures.
- Basic salary.
- HRA and allowances.
- Fixed and variable compensation.
- CTC breakdown.
- Employee and employer contributions.
- Attendance-linked payroll.
- Loss of pay calculations.
- Overtime payments.
- Bonuses and incentives.
- Reimbursements.
- Salary advances and loan deductions.
- Arrears and retroactive adjustments.
- Payroll proration.
- Monthly payroll runs.
- Payroll preview.
- Multi-level payroll approval.
- Payroll period locking.
- Salary revision management.
- Payslip generation.
- Password-protected payslips where appropriate.
- Bulk bank transfer file generation.
- Payment reconciliation.
- Full and final settlement.
- Payroll audit history.
- Payroll reports.
- Configurable statutory deduction rules.

## **Module 13 — Statutory compliance and taxation**

For the Indian market, design support for:

- Provident Fund (PF).
- Employee State Insurance (ESI).
- Professional Tax.
- Tax Deducted at Source (TDS).
- Labour Welfare Fund.
- Gratuity calculations.
- Statutory bonus calculations.
- Employee tax declarations.
- Investment proof submissions.
- Tax regime selection.
- Form 16 document management.
- Statutory contribution reports.
- Effective-date-based compliance rules.
- Compliance calendars and reminders.

**Important:** These rules cannot be implemented safely using arbitrary AI-generated formulas. Codex should build a configurable, versioned compliance engine, but actual statutory rates, eligibility, limits and reporting formats must be independently verified by qualified payroll and compliance professionals before processing real salaries.

## **Module 14 — Performance management**

- Employee goal setting.
- OKR management.
- KPI management.
- Individual and team goals.
- Monthly performance reviews.
- Quarterly reviews.
- Annual appraisals.
- Self-assessment.
- Manager assessment.
- Peer feedback.
- 360-degree feedback.
- Configurable rating scales.
- Weighted performance scores.
- Performance improvement plans.
- Review calibration.
- Promotion recommendations.
- Appraisal approval workflows.
- Performance history.
- Compensation review integration.

## **Module 15 — Learning and development**

- Internal training courses.
- Course categories.
- Training material uploads.
- Video and document lessons.
- Employee training assignment.
- Mandatory compliance training.
- Training assessments.
- Course completion tracking.
- Certificate generation.
- Employee skill matrix.
- Skill gap analysis.
- Training feedback.
- Training calendar.
- Training expense tracking.

## **Module 16 — Employee self-service portal**

- Personal dashboard.
- Employee profile.
- Profile update requests.
- Attendance check-in and check-out.
- Attendance history.
- Leave application.
- Leave balance.
- Payslip downloads.
- Tax declaration submission.
- Reimbursement requests.
- Timesheet submission.
- Company announcements.
- Assigned assets.
- Training courses.
- Performance goals.
- HR helpdesk.
- Company directory.
- Resignation requests.
- Employment document requests.

## **Module 17 — Manager self-service portal**

- Team dashboard.
- Team attendance.
- Team leave calendar.
- Leave approvals.
- Attendance correction approvals.
- Timesheet approvals.
- Expense approvals.
- Performance evaluations.
- Team goal management.
- Interview feedback.
- Hiring requests.
- Employee transfer requests.
- Delegation management.
- Team reports.

## **Module 18 — Expense and reimbursement management**

- Expense categories.
- Employee expense claims.
- Receipt and invoice uploads.
- Travel expenses.
- Mileage claims.
- Expense limits.
- Project and cost center allocation.
- Duplicate claim detection.
- Manager approval.
- Finance approval.
- Partial approval.
- Reimbursement tracking.
- Payroll-linked reimbursements.
- Expense analytics.

## **Module 19 — Timesheet and project management**

- Project creation.
- Client management.
- Project member assignment.
- Task creation.
- Daily and weekly timesheets.
- Billable and non-billable hours.
- Timesheet submission.
- Manager approval.
- Timesheet correction.
- Project utilization reports.
- Employee productivity reports based on declared work records.
- Project cost calculation.
- Payroll and billing integration.

## **Module 20 — Asset management**

- Laptop and desktop inventory.
- Mobile devices.
- Office equipment.
- Asset categories.
- Unique asset identification.
- Asset assignment.
- Asset return.
- Asset transfer.
- Asset condition tracking.
- Warranty tracking.
- Maintenance history.
- Lost or damaged asset reporting.
- Asset acknowledgement.
- Offboarding clearance integration.

## **Module 21 — Document management**

- Employee document storage.
- Company policy documents.
- Employment contracts.
- Offer letters.
- Experience letters.
- Relieving letters.
- Salary certificates.
- Appointment letters.
- Document templates.
- Document version history.
- Document expiration reminders.
- Document approval.
- Electronic signature integration.
- Secure document downloads.
- Document access history.
- Retention and deletion policies.

## **Module 22 — HR helpdesk and grievance management**

- Employee support tickets.
- Ticket categories.
- Priority levels.
- HR representative assignment.
- Internal comments.
- Employee-visible replies.
- File attachments.
- Ticket escalation.
- SLA tracking.
- Ticket resolution.
- Employee satisfaction feedback.
- Confidential grievance reporting.
- Restricted access to sensitive complaints.
- Anonymous reporting where appropriate.
- Ticket analytics.

## **Module 23 — Employee engagement**

- Company announcements.
- Employee surveys.
- Anonymous feedback.
- Employee recognition.
- Rewards and appreciation.
- Birthday and anniversary reminders.
- Company events.
- Employee polls.
- Employee engagement analytics.
- Internal knowledge base.

## **Module 24 — Offboarding and separation**

- Resignation submission.
- Resignation approval.
- Notice period calculation.
- Notice period waiver.
- Exit interview.
- Knowledge transfer checklist.
- Asset return.
- Department clearance.
- Finance clearance.
- IT account deactivation.
- Full and final settlement.
- Leave encashment.
- Experience letter generation.
- Relieving letter generation.
- Employee data archiving.
- Rehire eligibility tracking.

## **Module 25 — Workflow and approval engine**

This should be a reusable platform-level module instead of writing separate approval logic for every feature.

- Single-level approvals.
- Multi-level approvals.
- Sequential and parallel approvals.
- Conditional approval rules.
- Department-based routing.
- Role-based routing.
- Amount-based approval thresholds.
- Approval delegation.
- Escalation rules.
- Approval deadlines.
- Automatic reminders.
- Approval comments.
- Request cancellation.
- Approval history.
- Versioned workflow definitions.

Use it for leave, expenses, payroll, recruitment, employee changes and offboarding.

## **Module 26 — Notification and communication engine**

- In-app notifications.
- Email notifications.
- Web push notifications.
- Optional SMS integration.
- Optional WhatsApp Business integration.
- Notification preferences.
- Notification templates.
- Scheduled notifications.
- Bulk announcements.
- Retry mechanism.
- Failed notification tracking.
- Notification delivery history.
- Read and unread status.
- Real-time notification updates.
- Duplicate notification prevention.

## **Module 27 — Analytics and business intelligence**

- Employee headcount.
- Department distribution.
- Employee turnover.
- Employee retention.
- Attrition trends.
- Attendance percentage.
- Absenteeism reports.
- Overtime reports.
- Leave utilization.
- Payroll expenses.
- Recruitment funnel.
- Time to hire.
- Offer acceptance rate.
- Employee performance distribution.
- Training completion.
- Expense reports.
- Workforce utilization.
- Custom date filters.
- Department and branch filters.
- CSV, Excel and PDF exports.
- Scheduled report delivery.
- Role-restricted analytics.

## **Module 28 — Benefits management**

- Health insurance enrollment.
- Employee dependent information.
- Benefit eligibility.
- Insurance document management.
- Employee benefit selection.
- Flexible benefit plans.
- Benefit reimbursement.
- Enrollment periods.
- Benefit deduction integration.
- Benefit reports.

## **Module 29 — Workforce planning and succession**

- Headcount planning.
- Department staffing budgets.
- Position management.
- Vacancy tracking.
- Future hiring forecasts.
- Employee skill inventories.
- Succession planning.
- Critical position identification.
- Internal mobility.
- Workforce planning reports.

## **Module 30 — Integrations and developer platform**

- Versioned REST APIs.
- API documentation.
- Scoped API keys.
- Outbound webhooks.
- Webhook signature verification.
- Webhook retries.
- Google Workspace integration.
- Microsoft 365 integration.
- Slack and Teams integration.
- Biometric device adapters.
- Accounting software adapters.
- Payment gateway adapters.
- Calendar integration.
- Integration health monitoring.
- Data import and export.
- Integration configuration management.

## **Module 31 — Security, privacy and audit management**

- Organization-level data isolation.
- Database-level tenant safeguards.
- Encryption in transit.
- Encryption at rest.
- Sensitive field encryption where required.
- Password hashing.
- Secure secret management.
- API rate limiting.
- Security event logging.
- Append-only audit records.
- Employee data access logs.
- Payroll access logs.
- Configurable data retention.
- Employee data export requests.
- Privacy request management.
- Consent and policy acknowledgement where applicable.
- Secure file access.
- Malware scanning.
- Backup and restoration.
- Disaster recovery.
- Security incident management.
- Dependency vulnerability scanning.

## **Module 32 — AI-assisted HR features (optional)**

- HR policy question-answering chatbot.
- Job description drafting.
- Interview question generation.
- Employee feedback summarization.
- Training recommendations.
- Recruitment document summarization.
- Natural-language report queries.
- HR document search using RAG.
- Automated report summaries.

Do not allow AI to make autonomous hiring, firing, promotion or salary decisions. Keep sensitive decisions under human control and enforce the same tenant and permission restrictions on AI access.

## Product interface

| Design element    | Specification              |
| ----------------- | -------------------------- |
| Primary color     | Navy blue `#0F172A`        |
| Accent color      | Blue `#2563EB`             |
| Background        | `#F8FAFC`                  |
| Cards             | White                      |
| Primary text      | `#0F172A`                  |
| Secondary text    | `#64748B`                  |
| Success           | `#16A34A`                  |
| Warning           | `#D97706`                  |
| Error             | `#DC2626`                  |
| Typography        | Inter                      |
| Icons             | Lucide                     |
| Navigation        | Collapsible sidebar        |
| Themes            | Light and dark             |
| Responsive design | Desktop, tablet and mobile |
| Accessibility     | WCAG 2.2 AA target         |

### **Mandatory UI behavior**

Every page must have loading states, empty states, error states, permission-restricted actions, form validation, confirmation dialogs, pagination where required, responsive layouts and accessible keyboard navigation.

No non-functional buttons, fake dashboard statistics, hardcoded employee data or unfinished placeholder pages should appear in the production build.
# **11. Critical production business rules**

These are the features that distinguish a real enterprise application from a basic CRUD project.

| Scenario                                  | Required system behavior                                      |
| ----------------------------------------- | ------------------------------------------------------------- |
| Employee clicks check-in twice            | Prevent duplicate attendance sessions                         |
| Two managers approve the same leave       | Deduct leave balance only once                                |
| Employee applies for overlapping leave    | Reject conflicting dates                                      |
| Employee works overnight                  | Calculate attendance across date boundaries                   |
| Candidate conversion fails halfway        | Roll back incomplete employee creation                        |
| Payroll is generated twice                | Prevent duplicate finalized payroll                           |
| Salary changes after payroll finalization | Create an adjustment instead of overwriting history           |
| Email provider fails                      | Retry notification without repeating business operation       |
| Employee changes an API resource ID       | Reject unauthorized resource access                           |
| Company A requests Company B's data       | Deny access and record relevant security event                |
| Payment webhook arrives multiple times    | Process the payment event idempotently                        |
| Employee resigns                          | Revoke access according to approved separation policy         |
| Manager is unavailable                    | Route approval through authorized delegation                  |
| Company changes a leave policy            | Preserve historical calculations and policy versions          |
| Employee uploads a malicious file         | Quarantine or reject the file                                 |
| Database connection fails                 | Return controlled errors and preserve consistency             |
| Redis becomes unavailable                 | Preserve authoritative data and degrade safely where possible |
| Background worker crashes                 | Recover unfinished jobs without duplicate effects             |
| Company subscription expires              | Apply documented entitlement and grace-period rules           |
| Application deployment fails              | Restore service using a tested rollback procedure             |
# **14. Production readiness acceptance criteria**

Before selling the product to any organization, establish measurable release criteria.

| Area                             | Suggested release target                                              |
| -------------------------------- | --------------------------------------------------------------------- |
| API performance                  | p95 below 300 ms for selected normal CRUD endpoints under agreed load |
| Availability                     | Initial 99.9% service availability objective                          |
| Critical security tests          | All passing                                                           |
| Tenant isolation tests           | All passing                                                           |
| Critical business workflow tests | All passing                                                           |
| Unit test coverage               | Target 80% or higher for critical domain logic                        |
| Critical vulnerabilities         | Zero unresolved known critical vulnerabilities                        |
| Database backups                 | Automated and monitored                                               |
| Recovery point objective         | Target 1 hour or better                                               |
| Recovery time objective          | Target 4 hours or better                                              |
| Accessibility                    | WCAG 2.2 AA target                                                    |
| Financial calculations           | Independently verified                                                |
| Privacy and compliance           | Reviewed before commercial release                                    |
| Deployment rollback              | Tested                                                                |
| Monitoring and alerting          | Operational                                                           |
| External integrations            | Verified in applicable environments                                   |

These are proposed engineering targets. They must be measured through actual testing rather than simply written in the README.
