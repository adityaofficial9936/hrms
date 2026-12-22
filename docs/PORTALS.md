# Phase 12 · Employee and manager portals

Use synthetic records only. Choose a page under Workspace. All four features use the signed-in membership and the current company. Switching companies changes the visible records.

## My workspace

Open **View profile** to review your details and request changes through the existing profile workflow. The summary includes your upcoming requests, assigned equipment, unfinished training, seven recent attendance days, announcements and upcoming events. Quick links open the existing attendance, leave, simulated payslip, project time, expense, learning, performance, equipment, documents and approvals pages. **Directory** searches active names, job titles and departments. It omits emails and private profiles.

## My team

HR can assign an active manager through **Employees → Assign**. The manager page includes active direct reports in the same department, today's attendance, submitted time and claim counts, and upcoming approved or pending leave dates. Leave reasons are excluded. The endpoint rechecks the reporting line on every request. Refresh an open page after reassignment. An already rendered page cannot retract previously viewed data.

Links open existing review workflows with their own access rules. The legacy workspace and some approval screens still use department scope. Review these permissions before production. There is no new access to interview records. Hiring, transfer and employment letter requests can be raised as private cases. They do not change employment records. Tax declarations, formal resignation, automated transfer and hiring approvals, and manager interview feedback remain open.

## Helpdesk

1. Select **New request** and choose a named, active HR officer other than yourself. Only the reporter and selected officer can access the case through the application. Administrators and unassigned HR staff have no override. In shared mode officers also need support.handle. If no eligible officer exists, the form stays unavailable. Anonymous grievances are disabled.
2. Choose a category and priority. The evaluation deadlines are 72, 24 and 4 elapsed hours for Normal, High and Urgent. These defaults require operational review. Grievances accept text only. For other requests you may reference an already approved, unexpired Personal document. The original file retains its existing Documents permissions and is not made private by the case. Do not attach sensitive evidence to a general request.
3. Open **Conversation** to reply. The assigned officer can add an internal note visible only to that officer. Notes generate no reporter notification. Escalation flags a request once and alerts the same officer without widening access. Notifications omit content. Audit entries record the actor and generic activity.
4. The officer resolves the request with a visible explanation. The reporter may then give a single satisfaction score from one to five. Activity counts are limited to accessible cases. Each visible change advances the revision. Concurrent resolution attempts produce one resolution.
5. An officer losing HR privileges loses assigned access. There is no automatic reassignment or emergency override. Officer departure handling, retention, repeated reminders, encrypted evidence storage and grievance policy review are prerequisites for real cases.

## Community

HR and administrators publish company-wide announcements, dated events, knowledge guides and single-question polls or surveys. Colleagues can publish named recognition for another active employee. Recognition carries no monetary award. Automated birthday and anniversary reminders, rewards, moderation, editing and scheduling remain open.

Only the question author with current publishing privileges can close voting. A signed-in employee may respond once per question. Participation records contain employee and question identifiers. Only three aggregate counters store answer choices. No individual answer row is retained. Before closure the API omits all counts. After closure, fewer than five responses suppress all results permanently. At five or more, all three totals are visible company-wide. There are no subgroup results or respondent lists. This is aggregate feedback. It does not guarantee anonymity against privileged database observation or inference from known responses.

## Verification and rollout

V27 creates support_cases, case_messages, community_posts, pulse_polls and participation. Shared V28 adds forced company policies, scoped references, permissions and restricted update grants. Case access within a company is enforced in the service. Shared startup verifies 64 protected tables. Back up and restore the matching database and application together. Large lists need pagination and load tests. Live notifications, document scanning, independent accessibility and privacy reviews remain outstanding.

Run web/portal-check.mjs only on a fresh disposable loopback demo with PORTAL_TEST_URL set to http://127.0.0.1:18094/. It creates synthetic staff, changes assignments and exercises private case and community workflows.
