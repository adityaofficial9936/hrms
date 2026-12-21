# Approvals and notifications

## Try an approval

1. In a local demo, use an administrator to create an ordinary employee with a separate login. Use a synthetic account for evaluation.
2. Open **Approvals → Workflows → Create workflow**. Enter a name, leave Administrator as the reviewer, choose the hours per stage and publish.
3. Sign in as the employee in another browser session. Submit a new request. Use zero for a request without a monetary amount.
4. As the administrator, open **To review**. Check the details, add a comment and approve or reject. Rejections require a reason. The employee can see the outcome under **My requests** and **Notifications**. A reviewer can revisit decisions under **Reviewed**.

These requests record a decision. They do not move money, change leave balances or replace existing module approvals. Profile approval and rejection also write personal notifications.

## Routing and permissions

Only administrators publish rules. Revising the same name creates a new immutable version with the company currency. In-flight requests retain their version, department snapshot, tasks and amounts. A rule can use each of HR, Manager, Recruiter and Admin once. A threshold adds a final administrator review when the amount equals or exceeds it. Omit Admin from the base route when using this option.

The system picks the lowest active employee ID in each role excluding the requester. Managers must belong to the requester's department. All roles must resolve at submission. Parallel reviewers must all approve before the next stage opens. Rejection closes the request and cancels unfinished tasks. Only the requester can cancel a pending request. A request row lock serializes competing commands. The server checks the current task, active role and effective reviewer again on each decision.

A reviewer can delegate once per task to another active person in the required role and requesting department for less than 31 days. The original reviewer resumes authority at expiry. No self-approval or chained delegation is allowed. Changes that make a reviewer ineligible can require cancellation and resubmission. Administrators should check coverage before transferring or deactivating reviewers. The first implementation has no workload balancing, vacation calendar or automatic reassignment.

Review windows range from 1 to 720 hours per stage. The worker checks every 30 seconds, sends a reminder within the last 30 minutes and flags overdue reviews for administrators. Escalation never grants approval rights. The board shows at most 100 requests with actionable work first. The inbox shows 100 notices with unread first. Visible pages poll every 30 seconds.

## Delivery operations

Administrators can announce to the active employee list captured at scheduling. Blank time publishes immediately. A scheduled time uses the browser's local time. Use a fresh UUID for a new announcement or request and reuse the original UUID and payload on transport retry. The server rejects conflicting payloads. Notification bodies stay in the authenticated inbox.

In-app delivery is the default. For a controlled mail test configure the [shared mail settings](SHARED.md), set `peoplecore.alert-mail=true` and opt in from Notifications. Only new notices are queued. The worker checks active employment and preference at claim time. Email contains a generic sign-in prompt. No live provider was verified.

The notices table is the transactional outbox. Each recipient and event key is unique. Business records, events and notices commit together. Each shared worker transaction binds one active company, with forced row policies. A worker claims due rows using a five-minute lease and sends outside the transaction. Each workspace processes up to 25 delivery jobs per pass. Provider unavailability or authentication rejection retries after 2, 4 and 8 minutes, then stops at Failed. Timeouts, unexpected send failures and expired leases enter Review to prevent automatic duplicate sends. Sent means SMTP acceptance. Administrators can inspect the latest 100 delivery rows. Reconcile Review items against provider logs before any manual intervention. There is no automated reconciliation or requeue interface.

Fixed message templates, English text and polling are the initial scope. Browser push, SMS, WhatsApp, configurable templates, large batch throughput and live delivery remain unverified or unavailable. Use synthetic data until release checks pass.

## Storage and checks

V7 adds flow_rules, flow_requests, flow_tasks, flow_events, notices, notice_attempts and an employee email preference. V8 adds company-scoped references, forced row policies and runtime grants. The shared startup check covers 20 protected tables. Back up the matching application and database before upgrading. Restore the matching pair together if rollback is needed.

Run `WORKFORCE_TEST_URL=http://127.0.0.1:18086/ node approval-check.mjs` from web against a fresh disposable demo with default currency and Chrome. The test creates an employee and exercises separate employee and administrator browser sessions. Never run it against retained data.
