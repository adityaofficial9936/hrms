# REST contract

## Existing pilot under /api/v1

|Method|Routes|Caller|
|---|---|---|
|GET|/session, /careers|Public CSRF bootstrap and openings|
|POST|/auth/login, /careers|Session login and application with CSRF|
|POST|/auth/logout, /password|Session termination and password change|
|GET|/workspace|Authenticated role-scoped snapshot|
|POST|/departments, /employees/{id}/deactivate|Admin|
|POST, PATCH|/employees, /employees/{id} respectively|Admin or HR with account restrictions|
|POST|/jobs, /jobs/{id}/close|Hiring roles|
|PATCH|/applications/{id}/status|Hiring roles|
|POST|/attendance/check-in, /attendance/check-out, /leaves|Own records|
|PATCH|/leaves/{id}/{decision}|Owner cancellation or eligible reviewer|
|POST|/payroll/generate|Admin or HR simulation|
|POST, PATCH|/reviews, /reviews/{id} respectively|Authorized reviewer|

## Proposed changes

Introduce GET /memberships and POST /sessions/switch with a server-verified membership. Issue a fresh scope and clear browser state on switch. Incrementally replace /workspace with DTOs such as GET /employees?limit=25&sort=name and GET /attendance/me. Use stable ID tie-breakers, opaque tenant-bound cursors and a maximum page size of 100. Return items and nextCursor. Mask private fields before serialization. Document changes with Springdoc and contract tests. Retain incompatible legacy routes only in the isolated pilot.

For POST /applications/{id}/convert and financial commands, require Idempotency-Key scoped to tenant, principal and operation. Store request digest and result atomically. Identical retry returns the authorized prior result, changed payload returns 409. Conditional edits require the expected version. Return 201 and Location on creation, 204 for empty success, 400 for validation, 401 for missing authentication, 403 for missing permission, 404 for invisible resources, 409 for state conflict, 429 for limits and 503 for unavailable dependencies.

Use RFC 9457 application/problem+json with type, title, status, sanitized detail, instance, requestId and safe field errors. Propagate request IDs through outbox and logs. Never return stack traces, raw SQL or foreign identifiers. Verify inbound webhook bytes before processing, deduplicate by provider account and event, and route from a trusted account mapping.

## Phase 1 additions

- GET /api/v1/employees?after=0&limit=25 returns active directory entries ordered by employee ID. Admin and HR only. Send nextCursor as after for the next page. Null ends pagination. The page size is 1–100. Each item contains id, name, title and department. The legacy UI still reads /workspace for its broader datasets.
- GET /v3/api-docs exposes the generated OpenAPI description to administrators in dev. It is off in demo, staging and prod.
- GET /actuator/health/liveness and GET /actuator/health/readiness expose status only. Readiness includes PostgreSQL and Redis in dev, staging and prod. Demo readiness checks its H2 database.
- Requests receive a generated X-Request-ID. Auth, access, rate-limit, validation, constraint and database availability handlers use application/problem+json with requestId. Existing success shapes remain compatible. Unhandled framework failures may still use the default Spring error response.

## Shared profile only

The following routes are relative to /api/v1. First GET /session for the shared flag and CSRF value. Supply X-CSRF-TOKEN and the session cookie on writes. Send the access JWT as a Bearer credential on protected calls. The browser keeps it in memory.

|Method and route|Behavior|
|---|---|
|POST /auth/login|JSON username, purpose (login, activate or reset) and password for login. Returns a challenge identifier. Only eligible accounts receive mail.|
|POST /auth/verify|Challenge UUID, eight-digit code, new password for activation/reset and otp when enrolled. Returns accessToken, company and session. Sets the secure HttpOnly SameSite Strict refresh cookie.|
|POST /auth/refresh|Rotates the opaque cookie, returning a new five-minute JWT. Reuse revokes the session. Absolute session limit is eight hours.|
|GET /memberships|Active companies available to the verified account|
|POST /sessions/switch|Company UUID in the company field. Revokes the previous session on success. Load the new workspace from scratch.|
|GET /sessions, DELETE /sessions/{id}|List or revoke own sessions|
|POST /auth/logout, POST /auth/logout-all|Invalidate current session or every session for the account|
|POST /auth/authenticator, POST /auth/confirm|Current password starts a five-minute setup. Submit otp to confirm. Never log the returned setup key.|
|GET /auth/history|Last 25 account security events for the current company and global account|
|GET or POST /careers?company=north-demo|Openings and applications restricted to that company. Browser URL is /?company=north-demo#careers.|

All employee writes, pay records, reviews, attendance and leave paths still use the existing API. Shared employee creation links the account by normalized email and does not set a shared password. POST /password revokes all sessions in shared mode.

## Phase 3 workforce routes under /api/v1

Use the current session and CSRF token for writes. Organization settings, items, parent departments and scoped assignments are part of GET /workspace. Employee edits and assignment changes require the latest revision.

|Method|Path|Authorized use|
|---|---|---|
|POST|/organization/settings, /organization/items|Administrator configuration|
|PATCH|/departments|Administrator changes a parent|
|POST|/employees/import|Admin or HR sends a JSON object with a csv string and receives created and skipped counts|
|GET|/profiles/{id}|Self, HR or admin reads restricted history, submissions and records|
|POST|/profiles/me/changes|Submit personal details for review|
|POST|/profiles/changes/{id}/{decision}|Another HR or admin selects Approved or Rejected for a pending change ID|
|POST|/profiles/{id}/assignment|HR or admin updates employment and manager within role restrictions|
|POST|/profiles/{id}/records|HR or admin adds a permitted record for another employee|

See [workforce procedures](WORKFORCE.md) for limits and retry behavior.

## Phase 4 under /api/v1

Use the existing session and CSRF contract. All routes use the current company. See [approval behavior](APPROVALS.md) for deadlines and delivery states.

|Method|Path|Use|
|---|---|---|
|GET|/approvals|Published rules and the caller's requests, assigned tasks and previous decisions|
|POST|/approvals/rules|Admin publishes label, route, hours, optional threshold and current version, initially 0. MANAGER+HR>ADMIN means parallel manager and HR followed by admin|
|POST|/approvals|Submit a client UUID id, rule UUID, subject and decimal amount|
|GET|/approvals/{id}/history|Requester, current reviewer or previous decision maker sees events and comments|
|GET|/approvals/tasks/{task}/delegates|Eligible substitutes for the caller's task|
|POST|/approvals/{id}/tasks/{task}|Supply action Approved, Rejected or Delegated and note. Delegation requires delegate ID and expires timestamp with offset|
|POST|/approvals/{id}/cancel|Requester closes a pending request|
|GET|/notifications, /notifications/unread|Personal inbox and count, or just the unread count|
|POST|/notifications/{id}/read|Mark a published personal notice read|
|POST|/notifications/preferences|Set email boolean when configured|
|POST|/notifications/announce|Admin sends UUID id, message and optional at timestamp with offset|
|GET|/notifications/deliveries|Admin inspects delivery status and attempts|

## Phase 5 under /api/v1

Writes require CSRF protection. Public requests in shared mode require the company slug in the company query parameter. Pass the application code only in the body of the portal POST. See the [hiring guide](RECRUITMENT.md) for limits and scoring.

|Method|Path|Allowed operation|
|---|---|---|
|GET, POST|/careers|List public openings or apply with job, name, email, optional summary and pool_consent|
|POST|/careers/portal|Use code and action view, removeConsent, withdraw, start, focus, submit, accept or decline. Test actions include test UUID and submission includes ordered string answers with zero-based choices|
|POST|/internal-jobs|Signed-in internal application or referral|
|POST|/jobs, /jobs/{id}/close|Create an opening or close an accessible open position|
|POST|/jobs/{id}/manage|Admin or HR can approve or reject a requisition, assign a recruiter or record cost|
|POST|/jobs/agencies, /jobs/agencies/{id}/archive|Admin or HR registers or archives a source|
|POST|/applications/manual|Hiring staff records a sourced candidate for an accessible job|
|PATCH|/applications/{id}/status|Move one stage, reject, withdraw or schedule an interview with optional round UUID for rescheduling|
|GET|/applications/{id}|Read scoped history, interviews, submissions and offer|
|POST|/applications/{id}/events|Record a note, message, verification, scorecard, offer or review|
|POST|/applications/tests|Publish a reusable test with sections, questions, timing and grading rules|
|POST|/applications/{id}/invite, /applications/{id}/grade|Assign an eligible evaluator and expiry, or finalize manual points and feedback|

## Phase 6 under /api/v1

See [documents and onboarding](JOINING.md) for lifecycle and configuration. Authenticated routes use existing session or bearer authentication. Writes and downloads require CSRF protection. Multipart uploads use a file part named file.

|Method|Route|Action|
|---|---|---|
|GET|/documents, /documents/{id}/history|Read scoped document metadata and access history|
|POST|/documents|Upload with JSON metadata part including title, category, owner employee ID, optional previous UUID and dates|
|POST|/documents/letters|Create a text document for independent review|
|POST|/documents/{id}/{action}|HR rescan, approve, reject or archive|
|POST|/documents/{id}/download|Read authorized bytes as an attachment|
|GET|/onboarding|Assigned work for all users and scoped plans, templates and progress for HR|
|POST|/onboarding/templates, /onboarding/plans|HR registers department terms and creates a plan|
|POST|/onboarding/tasks/{task}|Assigned employee completes one open task|
|POST|/onboarding/plans/{plan}/witness|HR attests offline agreement and policy acceptance|
|POST|/onboarding/{applicant}/documents|HR supplies requested evidence for an offline hire|
|POST|/careers/portal|An onboarding applicant uses view or acknowledge with code and plan UUID|
|POST|/careers/documents|Upload requested evidence using X-Application-Code and the shared company query parameter where applicable|
|POST|/employees|Conversion with application now requires a matching job, completed tasks, acceptance, active buddy and any required approved evidence. A matching replay succeeds without changing credentials|

## Phase 7 attendance

Authenticated endpoints under /api/v1/attendance use the current membership. Writes require CSRF. See [time rules and limitations](TIME.md).

|Method|Suffix|Contract|
|---|---|---|
|GET|?from=YYYY-MM-DD|35-day scoped report, events, sessions, active roster, pending and in-range requests, current punch and cutoff. Defaults to 14 days before today.|
|POST|/check-in, /pause, /resume, /check-out|Own server-timed punch. Optional remote boolean at check-in.|
|POST|/events|HR or admin sends title, day, office (empty for company), category and annual.|
|POST|/roster|HR or admin sends employees array, from, through, start, end, grace, rest, flexible and includeOff. Returns covered assignment count.|
|POST|/requests|Own category Manual, Checkout or Shift, day, local date-times start and end, reason. Checkout uses the stored start.|
|POST|/requests/{id}/approve or /requests/{id}/reject|Independent authorized reviewer. Stale or out-of-scope requests fail.|
|POST|/close|Admin only. Send through as inclusive ISO date.|

## Phase 8 leave

Use the authenticated company context and CSRF for writes. See [leave rules](LEAVE.md). Dates are ISO local dates. The workspace returns scope-filtered history with fractional days, policy_date, review_stage and delegation fields.

|Method|Path under /api/v1|Contract|
|---|---|---|
|GET|/leaves|Company day, policy versions, own current balances in minutes, ledger and outstanding legacy reserves|
|POST|/leaves|kind, starts, ends, reason, optional integer hours from 1 through 8 on a single day|
|POST|/leaves/policies|HR or admin publishes kind, effective, allowance, carry, monthly, probationAllowed, sandwich and twoStep|
|POST|/leaves/credits|HR or admin sends a unique id UUID, employee, kind and positive integer days for another employee. Exact retries are safe.|
|POST|/leaves/{id}/delegate|Eligible reviewer sends employee and inclusive until date|
|PATCH|/leaves/{id}/approve or /reject or /cancel|Current reviewer decides or owner cancels. Duplicate or ineligible transitions fail.|

## Phase 9 payroll

The following routes are under /api/v1/payroll. They require HR or administrator and the shared payroll.generate permission where applicable. Include CSRF for writes. See [payroll simulation and boundaries](PAYROLL.md). Use ISO YYYY-MM for periods. Monetary fields accept up to two decimal places.

|Method|Suffix|Purpose|
|---|---|---|
|GET|/office|Staff input register, reviews and saved month references. liveEnabled is false.|
|POST|/structures|Employee, effective month and components including basic, housing, allowances, employeeContribution, employerContribution and overtimeRate|
|POST|/adjustments|UUID id, employee, period, category and positive amount. Reuse the ID on retry.|
|POST|/adjustments/{id}/reverse|Post one compensating entry in the specified period|
|POST|/rules|Propose dated percentage evidence with source, exampleReference and examples containing basis and expected result|
|POST|/checks|Record an independent input check using id, rule boolean and accepted boolean|
|POST|/rules/{id}/coverage|Replay checked versions for the same scope and specified period. Returns matching version IDs.|
|POST|/preview|Calculate the period and return preview plus a server fingerprint token|
|POST|/snapshots|Lock a simulation using the period, client UUID id and preview token|
|GET|/snapshots/{id}|Read the stored simulation|
|POST|/generate|Existing individual simulated INR payslip, separate from monthly previews|

## Phase 10 performance and learning

All routes below are under /api/v1 and require an active company session. Writes require CSRF. See [permissions, workflow and limitations](DEVELOPMENT.md).

|Method|Suffix|Contract|
|---|---|---|
|GET|/performance|Scoped appraisals, goals, ratings, published results, coordinator cycles and local date|
|POST|/performance/cycles|title, cadence, starts, ends, scale, selfWeight, peerWeight|
|POST|/performance/cycles/{id}/assign|employee, lead and optional peer IDs|
|POST|/performance/cycles/{id}/close|Close submissions permanently|
|POST|/performance/{id}/goals|Appraisal objective, kind and target|
|POST|/performance/{id}/goals/{goal}|Update achieved amount|
|POST|/performance/{id}/rate|Assigned actor submits rating and remarks|
|POST|/performance/{id}/publish|Independent coordinator submits summary, recommendation, optional calibrated score and due date|
|GET|/learning|Scoped courses, enrollments, progress and available policy references for staff|
|POST|/learning/courses|Optional retry UUID id, title, category, skill, lesson, optional video and material, question and solution|
|POST|/learning/courses/{id}/assign|learners array, due, mandatory and expense|
|POST|/learning/{id}/start|Begin own enrollment|
|POST|/learning/{id}/complete|Send answer. Returns passed and certificate ID on success.|
|POST|/learning/{id}/feedback|Send stars from 1 to 5 and feedback after completion|

## Phase 11 operations

Authenticated routes under /api/v1. Use the existing CSRF header on POST. See [Operations](OPERATIONS.md) for visibility and transitions. UUIDs identify operation records. Employee IDs are numeric.

|Method|Route|Input or result|
|---|---|---|
|GET|/expenses|Visible claims, payments, categories, receipt choices and assigned projects|
|POST|/expenses/categories|name, limitAmount, optional perKm|
|POST|/expenses/claims|id for retries, category, incurred, purpose, center, optional project and receipt, amount or distance|
|POST|/expenses/{id}/review|stage Submitted or Reviewed, amount including zero for rejection|
|POST|/expenses/{id}/payments|id for retries, reference, amount, optional previewMonth YYYY-MM|
|GET|/projects|Scoped projects, members, tasks and time records with staff-only costs|
|POST|/projects/clients|name|
|POST|/projects/create|client, name, hourly|
|POST|/projects/members|project, employee|
|POST|/projects/tasks|project, name|
|POST|/projects/entries|task, worked date, minutes, billable, description|
|POST|/projects/entries/{id}|revision and action Submit, Correct, Return or Approve. Correct requires minutes and note. Return requires note.|
|GET|/assets|Visible inventory and staff-only event history|
|POST|/assets/register|tag, category, name, condition, optional warranty date|
|POST|/assets/{id}|revision and action Assign, Transfer, Return, Acknowledge, Maintain, Restore, Lost or Damaged. Supply employee for assignment or transfer and condition for every action except acknowledgement.|

## Phase 12 portals

All routes below use /api/v1, current membership and existing CSRF protection on writes. See [Portal guide](PORTALS.md) for permissions and disclosure rules.

|Method|Route|Input or response|
|---|---|---|
|GET|/self-service|Own dashboard, company notices and limited active directory. No employee selector.|
|GET|/team|Manager only. Current direct reports, attendance, review counts and leave dates.|
|GET|/helpdesk|Visible cases, filtered messages, HR choices and eligible documents|
|POST|/helpdesk|UUID id, officer, category, priority, subject, message and optional attachment. Exact creation retries reuse the id.|
|POST|/helpdesk/{id}|UUID id for the action, current revision, action Reply, Internal, Escalate, Resolve or Rate. Supply message or rating from 1 to 5.|
|GET|/community|Posts, choices for recognition, questions and eligible closed results|
|POST|/community/posts|UUID id, kind Announcement, Event, Guide or Recognition, title and body. Events require eventDay and recognition requires recipient.|
|POST|/community/polls|UUID id, kind Survey or Poll and question|
|POST|/community/polls/{id}/vote|choice Positive, Neutral or Negative|
|POST|/community/polls/{id}/close|Author closes once. No body required.|

## Phase 13 lifecycle

Authenticated routes under /api/v1. Existing CSRF rules apply to writes. See [Lifecycle](LIFECYCLE.md) for date and access rules.

|Method|Route|Contract|
|---|---|---|
|GET|/exits|Own requests or administrator checklist with clearance and equipment status|
|POST|/exits|lastDay and reason|
|POST|/exits/{id}|action Withdraw, Decline, Schedule with lastDay, Handover, Interview or VerifyHandover with note, Department, Finance with settlement and encashment, or Archive with rehire|
|GET|/benefits|Plans, eligibility, own selections and staff-only aggregate counts|
|POST|/benefits|title, eligibility, opens, closes, starts, ends, monthly|
|POST|/benefits/{id}/enroll|dependents count from 0 to 99|
|GET|/planning|Staffing forecasts, training skills and author-only nominations|
|POST|/planning|department, title, horizon, seats, budget and critical|
|POST|/planning/{id}/succession|candidate employee ID and readiness|

## Phase 14 analytics

Authenticated /api/v1 routes with existing CSRF protection for POST. See [Analytics](ANALYTICS.md) for role restrictions, calculation definitions and expiry.

|Method|Route|Contract|
|---|---|---|
|GET|/analytics|Available offices, local date, zone, capabilities, schedule and own recent snapshot metadata|
|POST|/analytics|Inclusive start and end dates, optional department and office. Returns frozen metric rows with a snapshot UUID and expiry.|
|GET|/analytics/{id}|Reopen an authorized unexpired snapshot|
|POST|/analytics/{id}/download|Administrator format CSV, XLSX or PRINT. PRINT returns the authorized snapshot for browser printing.|
|POST|/analytics/schedule|Administrator enabled boolean for daily in-app reports|

## Phase 15 subscription sandbox

Routes use /api/v1/subscription. POST requires CSRF protection. Billing mutations are administrator-only and simulate local activity. See [Subscription controls](SUBSCRIPTIONS.md).

|Method|Suffix|Contract|
|---|---|---|
|GET|/ (base path without trailing slash)|Own support requests and administrator-only plan, usage and invoice history|
|POST|/trial|Start the single trial|
|POST|/invoices|UUID id and tier Core or Plus|
|POST|/invoices/{id}/void|Void an open invoice|
|POST|/invoices/{id}/payments|UUID eventId, amount and currency USD|
|POST|/features|enabled and current revision for daily delivery|
|POST|/support|UUID id, recipient employee ID, subject, purpose and minutes|
|POST|/support/{id}/usage|Recipient reads aggregate counts with audit|
|POST|/support/{id}/revoke|Granting administrator ends access|
|POST|/support/{id}/resolve|Recipient submits note and ends access|

## Integration evaluation under /api/v1/integrations

See [local protocol and signing](INTEGRATIONS.md). Management calls require a company administrator and normal session protections.

|Method|Relative path|Contract|
|---|---|---|
|GET|/|Management board at the base path without trailing slash|
|POST|/keys|label and days, returns id and one-time secret|
|POST|/keys/{id}/revoke|Revoke in current company|
|GET|/status|X-Company and X-Status-Key, returns configured and lastCheck only|
|POST|/probes|Client UUID id for retry-safe synthetic test|
|POST|/probes/{id}/review|outcome of Cancelled, Confirmed or NotReceived according to state|
|POST|/receipt|Signed receiver headers, no session required|
