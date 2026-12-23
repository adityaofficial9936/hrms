# SaaS feature register

[Phase 18 evidence and release blockers for Q01–Q16](docs/RELEASE.md)

Each row is a separate proposed acceptance test. Run the named capability with a permitted fixture, compare the result with the expected fixture, then repeat with a forbidden scope and verify no disclosure or mutation. Apply the module invariant to its end-to-end suite. Dependencies and delivery phase in each section apply to every row below it. P02 includes the tenant kernel of M01. M31 continues through P17.

**Pilot** indicates partial related behavior in the single-company application. **Planned** means no SaaS acceptance evidence. **External** needs provider or device verification. **Review** requires independent approval. **Optional** is disabled by default. No test ID here asserts a passing run. See [testing](docs/TESTING.md) for existing evidence and [contracts](docs/MASTER_PROMPT.md) for cross-cutting rules.

## M01 · SaaS platform administration

Development provisioning check passed for one company and its administrator membership. Email activation and sign-in remain pending.

P15 · Requires M02, M31. Provision once per owner request and deny suspended writes. [Sandbox scope and limits](docs/SUBSCRIPTIONS.md).

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F01-01|Super admin dashboard.|Planned|Counts and visible fields match the authorized fixture across pages|T01-01|
|F01-02|Company registration and tenant provisioning.|Partial|One valid request persists once and duplicate input cannot double-post|T01-02|
|F01-03|Company approval, suspension and reactivation.|Partial|Only eligible actors advance the task once with a recorded decision|T01-03|
|F01-04|Subscription plan management.|Partial|Verify subscription plan management against the approved business fixture and reject out-of-scope access|T01-04|
|F01-05|Free trial management.|Partial|Verify free trial management against the approved business fixture and reject out-of-scope access|T01-05|
|F01-06|Feature-based subscription restrictions.|Partial|Verify feature-based subscription restrictions against the approved business fixture and reject out-of-scope access|T01-06|
|F01-07|Employee-count-based billing.|Partial|Verify employee-count-based billing against the approved business fixture and reject out-of-scope access|T01-07|
|F01-08|Subscription upgrades and downgrades.|Partial|Verify subscription upgrades and downgrades against the approved business fixture and reject out-of-scope access|T01-08|
|F01-09|Payment gateway integration.|External|Match approved boundary examples and reject invalid inputs|T01-09|
|F01-10|Subscription invoices and payment history.|Partial|Counts and visible fields match the authorized fixture across pages|T01-10|
|F01-11|Tenant-specific storage and usage limits.|Partial|Reject unapproved content and unauthorized retrieval|T01-11|
|F01-12|Feature flags.|Partial|Verify feature flags against the approved business fixture and reject out-of-scope access|T01-12|
|F01-13|Custom branding and company logos.|Planned|Saved changes affect only the intended scope and version|T01-13|
|F01-14|Custom subdomain support.|Planned|Saved changes affect only the intended scope and version|T01-14|
|F01-15|Platform-wide announcements.|Planned|Only eligible recipients receive the intended event once|T01-15|
|F01-16|System health monitoring.|Planned|Verify system health monitoring against the approved business fixture and reject out-of-scope access|T01-16|
|F01-17|Customer support ticket management.|Partial|Saved changes affect only the intended scope and version|T01-17|
|F01-18|Controlled, audited support access.|Partial|Valid grant succeeds and invalid or revoked credentials fail|T01-18|
|F01-19|Tenant data export and account closure.|Planned|Counts and visible fields match the authorized fixture across pages|T01-19|

## M02 · Authentication and access management

P02 · Requires foundation. Revoked membership invalidates the next protected action.

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F02-01|Secure login.|Partial|Valid grant succeeds and invalid or revoked credentials fail|T02-01|
|F02-02|Invitation-based registration.|Partial|One valid request persists once and duplicate input cannot double-post|T02-02|
|F02-03|Email verification.|Partial|Only eligible recipients receive the intended event once|T02-03|
|F02-04|Forgot and reset password.|Partial|Valid grant succeeds and invalid or revoked credentials fail|T02-04|
|F02-05|Multi-factor authentication.|Local pass|Valid grant succeeds and invalid or revoked credentials fail|T02-05|
|F02-06|JWT access and refresh tokens.|Partial|Valid grant succeeds and invalid or revoked credentials fail|T02-06|
|F02-07|Refresh-token rotation.|Local pass|Valid grant succeeds and invalid or revoked credentials fail|T02-07|
|F02-08|Session and device management.|Partial|Valid grant succeeds and invalid or revoked credentials fail|T02-08|
|F02-09|Logout from all devices.|Local pass|Verify logout from all devices against the approved business fixture and reject out-of-scope access|T02-09|
|F02-10|Login attempt restrictions.|Partial|Valid grant succeeds and invalid or revoked credentials fail|T02-10|
|F02-11|Account lockout policies.|Partial|Saved changes affect only the intended scope and version|T02-11|
|F02-12|Configurable password policies.|Planned|Saved changes affect only the intended scope and version|T02-12|
|F02-13|Single sign-on using OIDC or SAML.|External|Verify single sign-on using oidc or saml against the approved business fixture and reject out-of-scope access|T02-13|
|F02-14|Role-based access control.|Local pass|Valid grant succeeds and invalid or revoked credentials fail|T02-14|
|F02-15|Permission-based access control.|Partial|Valid grant succeeds and invalid or revoked credentials fail|T02-15|
|F02-16|Resource-level authorization.|Partial|Verify resource-level authorization against the approved business fixture and reject out-of-scope access|T02-16|
|F02-17|Custom roles.|Planned|Saved changes affect only the intended scope and version|T02-17|
|F02-18|Temporary permission delegation.|Planned|Only eligible actors advance the task once with a recorded decision|T02-18|
|F02-19|Authentication audit history.|Partial|Counts and visible fields match the authorized fixture across pages|T02-19|
|F02-20|Employee account deactivation.|Local pass|Verify employee account deactivation against the approved business fixture and reject out-of-scope access|T02-20|

## M03 · Organization management

P03 · Requires M02. Reject reporting cycles and resolve effective settings by local date.

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F03-01|Multiple companies and legal entities.|Partial|Verify multiple companies and legal entities against the approved business fixture and reject out-of-scope access|T03-01|
|F03-02|Branch and office management.|Partial|Verify branch and office management against the approved business fixture and reject out-of-scope access|T03-02|
|F03-03|Department and subdepartment management.|Partial|Verify department and subdepartment management against the approved business fixture and reject out-of-scope access|T03-03|
|F03-04|Designation management.|Partial|Verify designation management against the approved business fixture and reject out-of-scope access|T03-04|
|F03-05|Job grades and employee levels.|Partial|Verify job grades and employee levels against the approved business fixture and reject out-of-scope access|T03-05|
|F03-06|Business units.|Partial|Verify business units against the approved business fixture and reject out-of-scope access|T03-06|
|F03-07|Cost centers.|Partial|Verify cost centers against the approved business fixture and reject out-of-scope access|T03-07|
|F03-08|Reporting hierarchy.|Partial|Counts and visible fields match the authorized fixture across pages|T03-08|
|F03-09|Interactive organization chart.|Partial|Counts and visible fields match the authorized fixture across pages|T03-09|
|F03-10|Multiple office locations.|Partial|Verify multiple office locations against the approved business fixture and reject out-of-scope access|T03-10|
|F03-11|Company policies.|Partial|Saved changes affect only the intended scope and version|T03-11|
|F03-12|Financial year configuration.|Partial|Saved changes affect only the intended scope and version|T03-12|
|F03-13|Working week configuration.|Partial|Saved changes affect only the intended scope and version|T03-13|
|F03-14|Time zone and currency configuration.|Partial|Saved changes affect only the intended scope and version|T03-14|
|F03-15|Employee ID generation rules.|Partial|Saved changes affect only the intended scope and version|T03-15|
|F03-16|Company branding.|Partial|Verify company branding against the approved business fixture and reject out-of-scope access|T03-16|
|F03-17|Holiday calendars.|Partial|Verify holiday calendars against the approved business fixture and reject out-of-scope access|T03-17|
|F03-18|Organization-specific custom fields.|Partial|Saved changes affect only the intended scope and version|T03-18|

## M04 · Employee information management (HRIS)

P03 · Requires M03. A transfer preserves prior assignment history and employee identity.

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F04-01|Centralized employee directory.|Partial|Counts and visible fields match the authorized fixture across pages|T04-01|
|F04-02|Personal and professional profiles.|Partial|Verify personal and professional profiles against the approved business fixture and reject out-of-scope access|T04-02|
|F04-03|Emergency contacts.|Partial|Verify emergency contacts against the approved business fixture and reject out-of-scope access|T04-03|
|F04-04|Educational qualifications.|Partial|Verify educational qualifications against the approved business fixture and reject out-of-scope access|T04-04|
|F04-05|Previous employment history.|Partial|Counts and visible fields match the authorized fixture across pages|T04-05|
|F04-06|Employee skills.|Partial|Verify employee skills against the approved business fixture and reject out-of-scope access|T04-06|
|F04-07|Employment contracts.|Partial|Verify employment contracts against the approved business fixture and reject out-of-scope access|T04-07|
|F04-08|Employee document management.|Planned|Verify employee document management against the approved business fixture and reject out-of-scope access|T04-08|
|F04-09|Bank account information with restricted access.|Partial|Valid grant succeeds and invalid or revoked credentials fail|T04-09|
|F04-10|Employee identification records.|Partial|Verify employee identification records against the approved business fixture and reject out-of-scope access|T04-10|
|F04-11|Permanent, temporary, contractual and intern employee types.|Partial|Verify permanent, temporary, contractual and intern employee types against the approved business fixture and reject out-of-scope access|T04-11|
|F04-12|Employee lifecycle status.|Partial|Current state and event order match the seeded timeline|T04-12|
|F04-13|Probation tracking.|Partial|Current state and event order match the seeded timeline|T04-13|
|F04-14|Confirmation letters.|Partial|Verify confirmation letters against the approved business fixture and reject out-of-scope access|T04-14|
|F04-15|Promotions and transfers.|Partial|Verify promotions and transfers against the approved business fixture and reject out-of-scope access|T04-15|
|F04-16|Department changes.|Partial|Verify department changes against the approved business fixture and reject out-of-scope access|T04-16|
|F04-17|Reporting manager changes.|Partial|Counts and visible fields match the authorized fixture across pages|T04-17|
|F04-18|Salary revision history.|Partial|Counts and visible fields match the authorized fixture across pages|T04-18|
|F04-19|Bulk employee import using CSV or Excel.|Partial|Invalid rows have indexed errors and retries create no duplicates|T04-19|
|F04-20|Employee data export.|Partial|Counts and visible fields match the authorized fixture across pages|T04-20|
|F04-21|Advanced search and filtering.|Partial|Counts and visible fields match the authorized fixture across pages|T04-21|
|F04-22|Employee profile change approval.|Partial|Only eligible actors advance the task once with a recorded decision|T04-22|
|F04-23|Complete employee activity history.|Partial|Counts and visible fields match the authorized fixture across pages|T04-23|

## M05 · Recruitment and applicant tracking system

P05 · Requires M04, M25. One application per opening and candidate survives a retry.

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F05-01|Manpower requisitions.|Partial|Verify manpower requisitions against the approved business fixture and reject out-of-scope access|T05-01|
|F05-02|Hiring budget approvals.|Partial|Only eligible actors advance the task once with a recorded decision|T05-02|
|F05-03|Job opening creation.|Partial|One valid request persists once and duplicate input cannot double-post|T05-03|
|F05-04|Public careers website.|Partial|Verify public careers website against the approved business fixture and reject out-of-scope access|T05-04|
|F05-05|Internal job postings.|Partial|Verify internal job postings against the approved business fixture and reject out-of-scope access|T05-05|
|F05-06|Candidate registration.|Partial|One valid request persists once and duplicate input cannot double-post|T05-06|
|F05-07|Resume upload.|Partial|Reject unapproved content and unauthorized retrieval|T05-07|
|F05-08|Job applications.|Partial|Verify job applications against the approved business fixture and reject out-of-scope access|T05-08|
|F05-09|Employee referrals.|Partial|Verify employee referrals against the approved business fixture and reject out-of-scope access|T05-09|
|F05-10|Recruitment agency management.|Partial|Verify recruitment agency management against the approved business fixture and reject out-of-scope access|T05-10|
|F05-11|Candidate talent pool.|Partial|Verify candidate talent pool against the approved business fixture and reject out-of-scope access|T05-11|
|F05-12|Duplicate application detection.|Partial|Verify duplicate application detection against the approved business fixture and reject out-of-scope access|T05-12|
|F05-13|Recruiter assignment.|Partial|One valid request persists once and duplicate input cannot double-post|T05-13|
|F05-14|Candidate shortlisting.|Partial|Verify candidate shortlisting against the approved business fixture and reject out-of-scope access|T05-14|
|F05-15|Custom recruitment pipelines.|Partial|Saved changes affect only the intended scope and version|T05-15|
|F05-16|Interview scheduling and rescheduling.|Partial|Verify interview scheduling and rescheduling against the approved business fixture and reject out-of-scope access|T05-16|
|F05-17|Multiple interview rounds.|Partial|Verify multiple interview rounds against the approved business fixture and reject out-of-scope access|T05-17|
|F05-18|Interview panel management.|Partial|Verify interview panel management against the approved business fixture and reject out-of-scope access|T05-18|
|F05-19|Interview scorecards.|Partial|Verify interview scorecards against the approved business fixture and reject out-of-scope access|T05-19|
|F05-20|Candidate feedback.|Partial|Verify candidate feedback against the approved business fixture and reject out-of-scope access|T05-20|
|F05-21|Candidate communication history.|Partial|Counts and visible fields match the authorized fixture across pages|T05-21|
|F05-22|Background verification tracking.|Partial|Valid grant succeeds and invalid or revoked credentials fail|T05-22|
|F05-23|Offer approval workflow.|Partial|Only eligible actors advance the task once with a recorded decision|T05-23|
|F05-24|Offer letter generation.|Partial|Verify offer letter generation against the approved business fixture and reject out-of-scope access|T05-24|
|F05-25|Offer acceptance and rejection.|Partial|Only eligible actors advance the task once with a recorded decision|T05-25|
|F05-26|Recruitment analytics.|Partial|Counts and visible fields match the authorized fixture across pages|T05-26|
|F05-27|Time-to-hire and cost-per-hire reports.|Partial|Counts and visible fields match the authorized fixture across pages|T05-27|
|F05-28|Candidate-to-employee conversion.|Partial|Verify candidate-to-employee conversion against the approved business fixture and reject out-of-scope access|T05-28|

## M06 · Assessment management

P05 · Requires M05. A late or repeated submission cannot change the recorded score.

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F06-01|Assessment creation.|Partial|One valid request persists once and duplicate input cannot double-post|T06-01|
|F06-02|Question banks.|Partial|Verify question banks against the approved business fixture and reject out-of-scope access|T06-02|
|F06-03|MCQ assessments.|Partial|Verify mcq assessments against the approved business fixture and reject out-of-scope access|T06-03|
|F06-04|Subjective assessments.|Partial|Verify subjective assessments against the approved business fixture and reject out-of-scope access|T06-04|
|F06-05|Coding assessments.|Partial|Verify coding assessments against the approved business fixture and reject out-of-scope access|T06-05|
|F06-06|Aptitude tests.|Partial|Verify aptitude tests against the approved business fixture and reject out-of-scope access|T06-06|
|F06-07|Section-wise assessments.|Partial|Verify section-wise assessments against the approved business fixture and reject out-of-scope access|T06-07|
|F06-08|Configurable time limits.|Partial|Verify configurable time limits against the approved business fixture and reject out-of-scope access|T06-08|
|F06-09|Randomized question order.|Partial|Verify randomized question order against the approved business fixture and reject out-of-scope access|T06-09|
|F06-10|Automatic MCQ evaluation.|Partial|Verify automatic mcq evaluation against the approved business fixture and reject out-of-scope access|T06-10|
|F06-11|Manual subjective and coding evaluation.|Partial|Verify manual subjective and coding evaluation against the approved business fixture and reject out-of-scope access|T06-11|
|F06-12|Passing criteria.|Partial|Verify passing criteria against the approved business fixture and reject out-of-scope access|T06-12|
|F06-13|Negative marking configuration.|Partial|Saved changes affect only the intended scope and version|T06-13|
|F06-14|Assessment attempt restrictions.|Partial|Verify assessment attempt restrictions against the approved business fixture and reject out-of-scope access|T06-14|
|F06-15|Assessment submission history.|Partial|Counts and visible fields match the authorized fixture across pages|T06-15|
|F06-16|Evaluator assignment.|Partial|One valid request persists once and duplicate input cannot double-post|T06-16|
|F06-17|Candidate assessment reports.|Partial|Counts and visible fields match the authorized fixture across pages|T06-17|
|F06-18|Assessment integrity event logging.|Partial|Verify assessment integrity event logging against the approved business fixture and reject out-of-scope access|T06-18|

## M07 · Employee onboarding

P06 · Requires M05, M21, M25. Conversion creates one linked employee or rolls back completely.

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F07-01|Preboarding portal.|Partial|Verify preboarding portal against the approved business fixture and reject out-of-scope access|T07-01|
|F07-02|Digital offer acceptance.|Partial|Verify digital offer acceptance against the approved business fixture and reject out-of-scope access|T07-02|
|F07-03|Document collection.|Partial|Verify document collection against the approved business fixture and reject out-of-scope access|T07-03|
|F07-04|Document verification.|Partial|Valid grant succeeds and invalid or revoked credentials fail|T07-04|
|F07-05|Employment agreement acceptance.|Partial|Verify employment agreement acceptance against the approved business fixture and reject out-of-scope access|T07-05|
|F07-06|Electronic signature provider integration.|External|Provider fixture reconciles after timeout and replay|T07-06|
|F07-07|Onboarding task templates.|Partial|Saved changes affect only the intended scope and version|T07-07|
|F07-08|Department-specific onboarding checklists.|Partial|Verify department-specific onboarding checklists against the approved business fixture and reject out-of-scope access|T07-08|
|F07-09|HR and IT task assignments.|Partial|One valid request persists once and duplicate input cannot double-post|T07-09|
|F07-10|Equipment allocation.|Partial|One valid request persists once and duplicate input cannot double-post|T07-10|
|F07-11|Employee account provisioning.|Partial|Verify employee account provisioning against the approved business fixture and reject out-of-scope access|T07-11|
|F07-12|Induction scheduling.|Partial|Verify induction scheduling against the approved business fixture and reject out-of-scope access|T07-12|
|F07-13|Policy acknowledgement.|Partial|Saved changes affect only the intended scope and version|T07-13|
|F07-14|Buddy assignment.|Partial|One valid request persists once and duplicate input cannot double-post|T07-14|
|F07-15|Onboarding progress tracking.|Partial|Current state and event order match the seeded timeline|T07-15|
|F07-16|Probation reminders.|Partial|Only eligible recipients receive the intended event once|T07-16|
|F07-17|Transactional candidate-to-employee conversion.|Partial|Verify transactional candidate-to-employee conversion against the approved business fixture and reject out-of-scope access|T07-17|

## M08 · Attendance management

P07 · Requires M09, M11. Concurrent punches open one session and preserve elapsed time overnight.

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F08-01|Web check-in and check-out.|Partial|Verify web check-in and check-out against the approved business fixture and reject out-of-scope access|T08-01|
|F08-02|Mobile-friendly attendance.|Partial|Verify mobile-friendly attendance against the approved business fixture and reject out-of-scope access|T08-02|
|F08-03|Office IP-based attendance.|Partial|Verify office ip-based attendance against the approved business fixture and reject out-of-scope access|T08-03|
|F08-04|Configurable Wi-Fi or network validation.|Partial|Verify configurable wi-fi or network validation against the approved business fixture and reject out-of-scope access|T08-04|
|F08-05|GPS-based attendance with appropriate employee notice.|Planned|Verify gps-based attendance with appropriate employee notice against the approved business fixture and reject out-of-scope access|T08-05|
|F08-06|Geofencing.|Planned|Verify geofencing against the approved business fixture and reject out-of-scope access|T08-06|
|F08-07|QR-based attendance.|Planned|Verify qr-based attendance against the approved business fixture and reject out-of-scope access|T08-07|
|F08-08|Biometric device integration.|External|Provider fixture reconciles after timeout and replay|T08-08|
|F08-09|Manual attendance entry.|Partial|Verify manual attendance entry against the approved business fixture and reject out-of-scope access|T08-09|
|F08-10|Multiple daily attendance sessions.|Partial|Valid grant succeeds and invalid or revoked credentials fail|T08-10|
|F08-11|Break tracking.|Partial|Current state and event order match the seeded timeline|T08-11|
|F08-12|Working hours calculation.|Partial|Match approved boundary examples and reject invalid inputs|T08-12|
|F08-13|Late arrival tracking.|Partial|Current state and event order match the seeded timeline|T08-13|
|F08-14|Early departure tracking.|Partial|Current state and event order match the seeded timeline|T08-14|
|F08-15|Overtime calculation.|Partial|Match approved boundary examples and reject invalid inputs|T08-15|
|F08-16|Half-day and full-day policies.|Partial|Saved changes affect only the intended scope and version|T08-16|
|F08-17|Attendance regularization.|Partial|Verify attendance regularization against the approved business fixture and reject out-of-scope access|T08-17|
|F08-18|Missed punch correction.|Partial|Verify missed punch correction against the approved business fixture and reject out-of-scope access|T08-18|
|F08-19|Manager approval workflow.|Partial|Only eligible actors advance the task once with a recorded decision|T08-19|
|F08-20|Remote work attendance.|Partial|Verify remote work attendance against the approved business fixture and reject out-of-scope access|T08-20|
|F08-21|Overnight shift support.|Partial|Verify overnight shift support against the approved business fixture and reject out-of-scope access|T08-21|
|F08-22|Attendance locking after payroll cutoff.|Partial|Verify attendance locking after payroll cutoff against the approved business fixture and reject out-of-scope access|T08-22|
|F08-23|Attendance history and reports.|Partial|Counts and visible fields match the authorized fixture across pages|T08-23|

## M09 · Shift and roster management

P07 · Requires M04, M11. Reject overlapping shifts and preserve published revisions.

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F09-01|Fixed shifts.|Partial|Verify fixed shifts against the approved business fixture and reject out-of-scope access|T09-01|
|F09-02|Rotational shifts.|Planned|Verify rotational shifts against the approved business fixture and reject out-of-scope access|T09-02|
|F09-03|Flexible shifts.|Partial|Verify flexible shifts against the approved business fixture and reject out-of-scope access|T09-03|
|F09-04|Night shifts.|Partial|Verify night shifts against the approved business fixture and reject out-of-scope access|T09-04|
|F09-05|Split shifts.|Planned|Verify split shifts against the approved business fixture and reject out-of-scope access|T09-05|
|F09-06|Weekly and monthly rosters.|Partial|Verify weekly and monthly rosters against the approved business fixture and reject out-of-scope access|T09-06|
|F09-07|Employee shift assignment.|Partial|One valid request persists once and duplicate input cannot double-post|T09-07|
|F09-08|Bulk shift allocation.|Partial|Invalid rows have indexed errors and retries create no duplicates|T09-08|
|F09-09|Shift swapping.|Planned|Verify shift swapping against the approved business fixture and reject out-of-scope access|T09-09|
|F09-10|Shift change requests.|Partial|Verify shift change requests against the approved business fixture and reject out-of-scope access|T09-10|
|F09-11|Manager approvals.|Partial|Only eligible actors advance the task once with a recorded decision|T09-11|
|F09-12|Grace periods.|Partial|Verify grace periods against the approved business fixture and reject out-of-scope access|T09-12|
|F09-13|Break policies.|Partial|Saved changes affect only the intended scope and version|T09-13|
|F09-14|Weekly off configuration.|Partial|Saved changes affect only the intended scope and version|T09-14|
|F09-15|Shift conflict detection.|Partial|Verify shift conflict detection against the approved business fixture and reject out-of-scope access|T09-15|
|F09-16|Shift reminders.|Planned|Only eligible recipients receive the intended event once|T09-16|
|F09-17|Overtime rules.|Planned|Saved changes affect only the intended scope and version|T09-17|

## M10 · Leave management

P08 · Requires M08, M11, M25. A racing decision posts at most one balance movement. [Phase 8 evidence and limitations](docs/LEAVE.md).

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F10-01|Configurable leave types.|Partial|Verify configurable leave types against the approved business fixture and reject out-of-scope access|T10-01|
|F10-02|Casual leave.|Partial|Verify casual leave against the approved business fixture and reject out-of-scope access|T10-02|
|F10-03|Sick leave.|Partial|Verify sick leave against the approved business fixture and reject out-of-scope access|T10-03|
|F10-04|Earned leave.|Partial|Verify earned leave against the approved business fixture and reject out-of-scope access|T10-04|
|F10-05|Maternity and paternity leave.|Planned|Verify maternity and paternity leave against the approved business fixture and reject out-of-scope access|T10-05|
|F10-06|Compensatory leave.|Partial|Verify compensatory leave against the approved business fixture and reject out-of-scope access|T10-06|
|F10-07|Unpaid leave.|Planned|Verify unpaid leave against the approved business fixture and reject out-of-scope access|T10-07|
|F10-08|Half-day leave.|Partial|Verify half-day leave against the approved business fixture and reject out-of-scope access|T10-08|
|F10-09|Hourly leave.|Partial|Verify hourly leave against the approved business fixture and reject out-of-scope access|T10-09|
|F10-10|Leave accrual.|Partial|Match approved boundary examples and reject invalid inputs|T10-10|
|F10-11|Leave allocation.|Partial|One valid request persists once and duplicate input cannot double-post|T10-11|
|F10-12|Carry-forward policies.|Partial|Saved changes affect only the intended scope and version|T10-12|
|F10-13|Leave encashment.|Planned|Verify leave encashment against the approved business fixture and reject out-of-scope access|T10-13|
|F10-14|Leave expiration.|Partial|Verify leave expiration against the approved business fixture and reject out-of-scope access|T10-14|
|F10-15|Probation-specific leave rules.|Partial|Saved changes affect only the intended scope and version|T10-15|
|F10-16|Holiday and weekend handling.|Partial|Verify holiday and weekend handling against the approved business fixture and reject out-of-scope access|T10-16|
|F10-17|Sandwich leave policies.|Partial|Saved changes affect only the intended scope and version|T10-17|
|F10-18|Leave application and cancellation.|Partial|Verify leave application and cancellation against the approved business fixture and reject out-of-scope access|T10-18|
|F10-19|Multi-level approvals.|Partial|Only eligible actors advance the task once with a recorded decision|T10-19|
|F10-20|Approval delegation.|Partial|Only eligible actors advance the task once with a recorded decision|T10-20|
|F10-21|Team leave calendar.|Partial|Verify team leave calendar against the approved business fixture and reject out-of-scope access|T10-21|
|F10-22|Leave balance ledger.|Partial|Match approved boundary examples and reject invalid inputs|T10-22|
|F10-23|Leave history.|Partial|Counts and visible fields match the authorized fixture across pages|T10-23|
|F10-24|Concurrent approval protection.|Partial|Only eligible actors advance the task once with a recorded decision|T10-24|
|F10-25|Negative balance restrictions.|Partial|Match approved boundary examples and reject invalid inputs|T10-25|

## M11 · Holiday and calendar management

P07 · Requires M03. Selected site and local date determine holiday applicability.

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F11-01|National and regional holidays.|Partial|Verify national and regional holidays against the approved business fixture and reject out-of-scope access|T11-01|
|F11-02|Branch-specific holiday calendars.|Partial|Verify branch-specific holiday calendars against the approved business fixture and reject out-of-scope access|T11-02|
|F11-03|Optional and restricted holidays.|Partial|Verify optional and restricted holidays against the approved business fixture and reject out-of-scope access|T11-03|
|F11-04|Recurring company events.|Partial|Verify recurring company events against the approved business fixture and reject out-of-scope access|T11-04|
|F11-05|Employee birthdays.|Planned|Verify employee birthdays against the approved business fixture and reject out-of-scope access|T11-05|
|F11-06|Work anniversaries.|Planned|Verify work anniversaries against the approved business fixture and reject out-of-scope access|T11-06|
|F11-07|Interview calendar.|Planned|Verify interview calendar against the approved business fixture and reject out-of-scope access|T11-07|
|F11-08|Team availability calendar.|Planned|Verify team availability calendar against the approved business fixture and reject out-of-scope access|T11-08|
|F11-09|Google Calendar and Outlook integration.|External|Provider fixture reconciles after timeout and replay|T11-09|
|F11-10|Calendar export.|Partial|Counts and visible fields match the authorized fixture across pages|T11-10|

## M12 · Payroll management

P09 · Requires M08, M10, M13, M25. Finalized amounts stay immutable after a salary change. [Simulation evidence and live blockers](docs/PAYROLL.md).

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F12-01|Employee salary structures.|Partial|Match approved boundary examples and reject invalid inputs|T12-01|
|F12-02|Basic salary.|Partial|Match approved boundary examples and reject invalid inputs|T12-02|
|F12-03|HRA and allowances.|Partial|Verify hra and allowances against the approved business fixture and reject out-of-scope access|T12-03|
|F12-04|Fixed and variable compensation.|Partial|Verify fixed and variable compensation against the approved business fixture and reject out-of-scope access|T12-04|
|F12-05|CTC breakdown.|Partial|Verify ctc breakdown against the approved business fixture and reject out-of-scope access|T12-05|
|F12-06|Employee and employer contributions.|Partial|Verify employee and employer contributions against the approved business fixture and reject out-of-scope access|T12-06|
|F12-07|Attendance-linked payroll.|Partial|Verify attendance-linked payroll against the approved business fixture and reject out-of-scope access|T12-07|
|F12-08|Loss of pay calculations.|Partial|Match approved boundary examples and reject invalid inputs|T12-08|
|F12-09|Overtime payments.|Partial|Match approved boundary examples and reject invalid inputs|T12-09|
|F12-10|Bonuses and incentives.|Partial|Verify bonuses and incentives against the approved business fixture and reject out-of-scope access|T12-10|
|F12-11|Reimbursements.|Partial|Verify reimbursements against the approved business fixture and reject out-of-scope access|T12-11|
|F12-12|Salary advances and loan deductions.|Partial|Match approved boundary examples and reject invalid inputs|T12-12|
|F12-13|Arrears and retroactive adjustments.|Partial|Verify arrears and retroactive adjustments against the approved business fixture and reject out-of-scope access|T12-13|
|F12-14|Payroll proration.|Partial|Match approved boundary examples and reject invalid inputs|T12-14|
|F12-15|Monthly payroll runs.|Partial|Verify monthly payroll runs against the approved business fixture and reject out-of-scope access|T12-15|
|F12-16|Payroll preview.|Partial|Verify payroll preview against the approved business fixture and reject out-of-scope access|T12-16|
|F12-17|Multi-level payroll approval.|Planned|Only eligible actors advance the task once with a recorded decision|T12-17|
|F12-18|Payroll period locking.|Partial|Verify payroll period locking against the approved business fixture and reject out-of-scope access|T12-18|
|F12-19|Salary revision management.|Partial|Match approved boundary examples and reject invalid inputs|T12-19|
|F12-20|Payslip generation.|Pilot|Verify payslip generation against the approved business fixture and reject out-of-scope access|T12-20|
|F12-21|Password-protected payslips where appropriate.|Planned|Valid grant succeeds and invalid or revoked credentials fail|T12-21|
|F12-22|Bulk bank transfer file generation.|Planned|Invalid rows have indexed errors and retries create no duplicates|T12-22|
|F12-23|Payment reconciliation.|Planned|Match approved boundary examples and reject invalid inputs|T12-23|
|F12-24|Full and final settlement.|Planned|Verify full and final settlement against the approved business fixture and reject out-of-scope access|T12-24|
|F12-25|Payroll audit history.|Partial|Counts and visible fields match the authorized fixture across pages|T12-25|
|F12-26|Payroll reports.|Partial|Counts and visible fields match the authorized fixture across pages|T12-26|
|F12-27|Configurable statutory deduction rules.|Partial|Match approved boundary examples and reject invalid inputs|T12-27|

## M13 · Statutory compliance and taxation

P09 · Requires M04. Missing or unverified rule versions block live calculation.

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F13-01|Provident Fund (PF).|Review|Verify provident fund (pf) against the approved business fixture and reject out-of-scope access|T13-01|
|F13-02|Employee State Insurance (ESI).|Review|Verify employee state insurance (esi) against the approved business fixture and reject out-of-scope access|T13-02|
|F13-03|Professional Tax.|Review|Match approved boundary examples and reject invalid inputs|T13-03|
|F13-04|Tax Deducted at Source (TDS).|Review|Match approved boundary examples and reject invalid inputs|T13-04|
|F13-05|Labour Welfare Fund.|Review|Verify labour welfare fund against the approved business fixture and reject out-of-scope access|T13-05|
|F13-06|Gratuity calculations.|Review|Match approved boundary examples and reject invalid inputs|T13-06|
|F13-07|Statutory bonus calculations.|Review|Match approved boundary examples and reject invalid inputs|T13-07|
|F13-08|Employee tax declarations.|Review|Match approved boundary examples and reject invalid inputs|T13-08|
|F13-09|Investment proof submissions.|Review|One valid request persists once and duplicate input cannot double-post|T13-09|
|F13-10|Tax regime selection.|Review|Match approved boundary examples and reject invalid inputs|T13-10|
|F13-11|Form 16 document management.|Review|Verify form 16 document management against the approved business fixture and reject out-of-scope access|T13-11|
|F13-12|Statutory contribution reports.|Review|Counts and visible fields match the authorized fixture across pages|T13-12|
|F13-13|Effective-date-based compliance rules.|Review|Saved changes affect only the intended scope and version|T13-13|
|F13-14|Compliance calendars and reminders.|Review|Only eligible recipients receive the intended event once|T13-14|

## M14 · Performance management

P10 · Requires M04, M25. Only assigned reviewers can submit before the cycle closes. [Phase 10 implementation and limits](docs/DEVELOPMENT.md).

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F14-01|Employee goal setting.|Partial|Saved changes affect only the intended scope and version|T14-01|
|F14-02|OKR management.|Partial|Verify okr management against the approved business fixture and reject out-of-scope access|T14-02|
|F14-03|KPI management.|Partial|Verify kpi management against the approved business fixture and reject out-of-scope access|T14-03|
|F14-04|Individual and team goals.|Partial|Verify individual and team goals against the approved business fixture and reject out-of-scope access|T14-04|
|F14-05|Monthly performance reviews.|Partial|Verify monthly performance reviews against the approved business fixture and reject out-of-scope access|T14-05|
|F14-06|Quarterly reviews.|Partial|Verify quarterly reviews against the approved business fixture and reject out-of-scope access|T14-06|
|F14-07|Annual appraisals.|Partial|Verify annual appraisals against the approved business fixture and reject out-of-scope access|T14-07|
|F14-08|Self-assessment.|Partial|Verify self-assessment against the approved business fixture and reject out-of-scope access|T14-08|
|F14-09|Manager assessment.|Partial|Verify manager assessment against the approved business fixture and reject out-of-scope access|T14-09|
|F14-10|Peer feedback.|Partial|Verify peer feedback against the approved business fixture and reject out-of-scope access|T14-10|
|F14-11|360-degree feedback.|Partial|Verify 360-degree feedback against the approved business fixture and reject out-of-scope access|T14-11|
|F14-12|Configurable rating scales.|Partial|Verify configurable rating scales against the approved business fixture and reject out-of-scope access|T14-12|
|F14-13|Weighted performance scores.|Partial|Verify weighted performance scores against the approved business fixture and reject out-of-scope access|T14-13|
|F14-14|Performance improvement plans.|Partial|Verify performance improvement plans against the approved business fixture and reject out-of-scope access|T14-14|
|F14-15|Review calibration.|Partial|Verify review calibration against the approved business fixture and reject out-of-scope access|T14-15|
|F14-16|Promotion recommendations.|Partial|Verify promotion recommendations against the approved business fixture and reject out-of-scope access|T14-16|
|F14-17|Appraisal approval workflows.|Partial|Only eligible actors advance the task once with a recorded decision|T14-17|
|F14-18|Performance history.|Partial|Counts and visible fields match the authorized fixture across pages|T14-18|
|F14-19|Compensation review integration.|Planned|Provider fixture reconciles after timeout and replay|T14-19|

## M15 · Learning and development

P10 · Requires M04. Record completion once per learner and course version. [Phase 10 implementation and limits](docs/DEVELOPMENT.md).

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F15-01|Internal training courses.|Partial|Verify internal training courses against the approved business fixture and reject out-of-scope access|T15-01|
|F15-02|Course categories.|Partial|Verify course categories against the approved business fixture and reject out-of-scope access|T15-02|
|F15-03|Training material uploads.|Partial|Reject unapproved content and unauthorized retrieval|T15-03|
|F15-04|Video and document lessons.|Partial|Verify video and document lessons against the approved business fixture and reject out-of-scope access|T15-04|
|F15-05|Employee training assignment.|Partial|One valid request persists once and duplicate input cannot double-post|T15-05|
|F15-06|Mandatory compliance training.|Partial|Verify mandatory compliance training against the approved business fixture and reject out-of-scope access|T15-06|
|F15-07|Training assessments.|Partial|Verify training assessments against the approved business fixture and reject out-of-scope access|T15-07|
|F15-08|Course completion tracking.|Partial|Current state and event order match the seeded timeline|T15-08|
|F15-09|Certificate generation.|Partial|Verify certificate generation against the approved business fixture and reject out-of-scope access|T15-09|
|F15-10|Employee skill matrix.|Partial|Verify employee skill matrix against the approved business fixture and reject out-of-scope access|T15-10|
|F15-11|Skill gap analysis.|Partial|Verify skill gap analysis against the approved business fixture and reject out-of-scope access|T15-11|
|F15-12|Training feedback.|Partial|Verify training feedback against the approved business fixture and reject out-of-scope access|T15-12|
|F15-13|Training calendar.|Partial|Verify training calendar against the approved business fixture and reject out-of-scope access|T15-13|
|F15-14|Training expense tracking.|Partial|Current state and event order match the seeded timeline|T15-14|

## M16 · Employee self-service portal

P12 · Requires M04, M10, M12. Changing the employee identifier never returns a colleague’s private records. [Implementation and limits](docs/PORTALS.md).

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F16-01|Personal dashboard.|Partial|Counts and visible fields match the authorized fixture across pages|T16-01|
|F16-02|Employee profile.|Partial|Verify employee profile against the approved business fixture and reject out-of-scope access|T16-02|
|F16-03|Profile update requests.|Partial|Verify profile update requests against the approved business fixture and reject out-of-scope access|T16-03|
|F16-04|Attendance check-in and check-out.|Partial|Verify attendance check-in and check-out against the approved business fixture and reject out-of-scope access|T16-04|
|F16-05|Attendance history.|Partial|Counts and visible fields match the authorized fixture across pages|T16-05|
|F16-06|Leave application.|Partial|Verify leave application against the approved business fixture and reject out-of-scope access|T16-06|
|F16-07|Leave balance.|Partial|Match approved boundary examples and reject invalid inputs|T16-07|
|F16-08|Payslip downloads.|Partial|Reject unapproved content and unauthorized retrieval|T16-08|
|F16-09|Tax declaration submission.|Planned|Match approved boundary examples and reject invalid inputs|T16-09|
|F16-10|Reimbursement requests.|Partial|Verify reimbursement requests against the approved business fixture and reject out-of-scope access|T16-10|
|F16-11|Timesheet submission.|Partial|One valid request persists once and duplicate input cannot double-post|T16-11|
|F16-12|Company announcements.|Partial|Only eligible recipients receive the intended event once|T16-12|
|F16-13|Assigned assets.|Partial|Verify assigned assets against the approved business fixture and reject out-of-scope access|T16-13|
|F16-14|Training courses.|Partial|Verify training courses against the approved business fixture and reject out-of-scope access|T16-14|
|F16-15|Performance goals.|Partial|Verify performance goals against the approved business fixture and reject out-of-scope access|T16-15|
|F16-16|HR helpdesk.|Partial|Verify hr helpdesk against the approved business fixture and reject out-of-scope access|T16-16|
|F16-17|Company directory.|Partial|Counts and visible fields match the authorized fixture across pages|T16-17|
|F16-18|Resignation requests.|Partial|Verify resignation requests against the approved business fixture and reject out-of-scope access|T16-18|
|F16-19|Employment document requests.|Partial|Verify employment document requests against the approved business fixture and reject out-of-scope access|T16-19|

## M17 · Manager self-service portal

P12 · Requires M04, M25. Removing a reporting relationship removes team access immediately. [Implementation and limits](docs/PORTALS.md).

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F17-01|Team dashboard.|Partial|Counts and visible fields match the authorized fixture across pages|T17-01|
|F17-02|Team attendance.|Partial|Verify team attendance against the approved business fixture and reject out-of-scope access|T17-02|
|F17-03|Team leave calendar.|Partial|Verify team leave calendar against the approved business fixture and reject out-of-scope access|T17-03|
|F17-04|Leave approvals.|Partial|Only eligible actors advance the task once with a recorded decision|T17-04|
|F17-05|Attendance correction approvals.|Partial|Only eligible actors advance the task once with a recorded decision|T17-05|
|F17-06|Timesheet approvals.|Partial|Only eligible actors advance the task once with a recorded decision|T17-06|
|F17-07|Expense approvals.|Partial|Only eligible actors advance the task once with a recorded decision|T17-07|
|F17-08|Performance evaluations.|Partial|Verify performance evaluations against the approved business fixture and reject out-of-scope access|T17-08|
|F17-09|Team goal management.|Partial|Verify team goal management against the approved business fixture and reject out-of-scope access|T17-09|
|F17-10|Interview feedback.|Planned|Verify interview feedback against the approved business fixture and reject out-of-scope access|T17-10|
|F17-11|Hiring requests.|Partial|Verify hiring requests against the approved business fixture and reject out-of-scope access|T17-11|
|F17-12|Employee transfer requests.|Partial|Verify employee transfer requests against the approved business fixture and reject out-of-scope access|T17-12|
|F17-13|Delegation management.|Partial|Only eligible actors advance the task once with a recorded decision|T17-13|
|F17-14|Team reports.|Partial|Counts and visible fields match the authorized fixture across pages|T17-14|

## M18 · Expense and reimbursement management

P11 · Requires M04, M21, M25. Approved amount never exceeds the claim and reimbursement posts once. [Implementation and limits](docs/OPERATIONS.md).

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F18-01|Expense categories.|Partial|Verify expense categories against the approved business fixture and reject out-of-scope access|T18-01|
|F18-02|Employee expense claims.|Partial|Verify employee expense claims against the approved business fixture and reject out-of-scope access|T18-02|
|F18-03|Receipt and invoice uploads.|Partial|Reject unapproved content and unauthorized retrieval|T18-03|
|F18-04|Travel expenses.|Partial|Verify travel expenses against the approved business fixture and reject out-of-scope access|T18-04|
|F18-05|Mileage claims.|Partial|Verify mileage claims against the approved business fixture and reject out-of-scope access|T18-05|
|F18-06|Expense limits.|Partial|Verify expense limits against the approved business fixture and reject out-of-scope access|T18-06|
|F18-07|Project and cost center allocation.|Partial|One valid request persists once and duplicate input cannot double-post|T18-07|
|F18-08|Duplicate claim detection.|Partial|Verify duplicate claim detection against the approved business fixture and reject out-of-scope access|T18-08|
|F18-09|Manager approval.|Partial|Only eligible actors advance the task once with a recorded decision|T18-09|
|F18-10|Finance approval.|Partial|Only eligible actors advance the task once with a recorded decision|T18-10|
|F18-11|Partial approval.|Partial|Only eligible actors advance the task once with a recorded decision|T18-11|
|F18-12|Reimbursement tracking.|Partial|Current state and event order match the seeded timeline|T18-12|
|F18-13|Payroll-linked reimbursements.|Partial|Verify payroll-linked reimbursements against the approved business fixture and reject out-of-scope access|T18-13|
|F18-14|Expense analytics.|Partial|Counts and visible fields match the authorized fixture across pages|T18-14|

## M19 · Timesheet and project management

P11 · Requires M04, M25. Locked entries cannot be changed after approval. [Implementation and limits](docs/OPERATIONS.md).

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F19-01|Project creation.|Partial|One valid request persists once and duplicate input cannot double-post|T19-01|
|F19-02|Client management.|Partial|Verify client management against the approved business fixture and reject out-of-scope access|T19-02|
|F19-03|Project member assignment.|Partial|One valid request persists once and duplicate input cannot double-post|T19-03|
|F19-04|Task creation.|Partial|One valid request persists once and duplicate input cannot double-post|T19-04|
|F19-05|Daily and weekly timesheets.|Partial|Verify daily and weekly timesheets against the approved business fixture and reject out-of-scope access|T19-05|
|F19-06|Billable and non-billable hours.|Partial|Verify billable and non-billable hours against the approved business fixture and reject out-of-scope access|T19-06|
|F19-07|Timesheet submission.|Partial|One valid request persists once and duplicate input cannot double-post|T19-07|
|F19-08|Manager approval.|Partial|Only eligible actors advance the task once with a recorded decision|T19-08|
|F19-09|Timesheet correction.|Partial|Verify timesheet correction against the approved business fixture and reject out-of-scope access|T19-09|
|F19-10|Project utilization reports.|Partial|Counts and visible fields match the authorized fixture across pages|T19-10|
|F19-11|Employee productivity reports based on declared work records.|Partial|Counts and visible fields match the authorized fixture across pages|T19-11|
|F19-12|Project cost calculation.|Partial|Match approved boundary examples and reject invalid inputs|T19-12|
|F19-13|Payroll and billing integration.|Planned|Provider fixture reconciles after timeout and replay|T19-13|

## M20 · Asset management

P11 · Requires M04. One asset has at most one active custodian. [Implementation and limits](docs/OPERATIONS.md).

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F20-01|Laptop and desktop inventory.|Partial|Verify laptop and desktop inventory against the approved business fixture and reject out-of-scope access|T20-01|
|F20-02|Mobile devices.|Partial|Verify mobile devices against the approved business fixture and reject out-of-scope access|T20-02|
|F20-03|Office equipment.|Partial|Verify office equipment against the approved business fixture and reject out-of-scope access|T20-03|
|F20-04|Asset categories.|Partial|Verify asset categories against the approved business fixture and reject out-of-scope access|T20-04|
|F20-05|Unique asset identification.|Partial|Verify unique asset identification against the approved business fixture and reject out-of-scope access|T20-05|
|F20-06|Asset assignment.|Partial|One valid request persists once and duplicate input cannot double-post|T20-06|
|F20-07|Asset return.|Partial|Verify asset return against the approved business fixture and reject out-of-scope access|T20-07|
|F20-08|Asset transfer.|Partial|Verify asset transfer against the approved business fixture and reject out-of-scope access|T20-08|
|F20-09|Asset condition tracking.|Partial|Current state and event order match the seeded timeline|T20-09|
|F20-10|Warranty tracking.|Partial|Current state and event order match the seeded timeline|T20-10|
|F20-11|Maintenance history.|Partial|Counts and visible fields match the authorized fixture across pages|T20-11|
|F20-12|Lost or damaged asset reporting.|Partial|Counts and visible fields match the authorized fixture across pages|T20-12|
|F20-13|Asset acknowledgement.|Partial|Verify asset acknowledgement against the approved business fixture and reject out-of-scope access|T20-13|
|F20-14|Offboarding clearance integration.|Planned|Provider fixture reconciles after timeout and replay|T20-14|

## M21 · Document management

P06 · Requires M02, M31. Quarantined objects never receive a download grant.

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F21-01|Employee document storage.|Partial|Reject unapproved content and unauthorized retrieval|T21-01|
|F21-02|Company policy documents.|Partial|Saved changes affect only the intended scope and version|T21-02|
|F21-03|Employment contracts.|Partial|Verify employment contracts against the approved business fixture and reject out-of-scope access|T21-03|
|F21-04|Offer letters.|Partial|Verify offer letters against the approved business fixture and reject out-of-scope access|T21-04|
|F21-05|Experience letters.|Partial|Verify experience letters against the approved business fixture and reject out-of-scope access|T21-05|
|F21-06|Relieving letters.|Partial|Verify relieving letters against the approved business fixture and reject out-of-scope access|T21-06|
|F21-07|Salary certificates.|Partial|Match approved boundary examples and reject invalid inputs|T21-07|
|F21-08|Appointment letters.|Partial|Verify appointment letters against the approved business fixture and reject out-of-scope access|T21-08|
|F21-09|Document templates.|Partial|Saved changes affect only the intended scope and version|T21-09|
|F21-10|Document version history.|Partial|Counts and visible fields match the authorized fixture across pages|T21-10|
|F21-11|Document expiration reminders.|Partial|Only eligible recipients receive the intended event once|T21-11|
|F21-12|Document approval.|Partial|Only eligible actors advance the task once with a recorded decision|T21-12|
|F21-13|Electronic signature integration.|External|Provider fixture reconciles after timeout and replay|T21-13|
|F21-14|Secure document downloads.|Partial|Reject unapproved content and unauthorized retrieval|T21-14|
|F21-15|Document access history.|Partial|Counts and visible fields match the authorized fixture across pages|T21-15|
|F21-16|Retention and deletion policies.|Partial|Saved changes affect only the intended scope and version|T21-16|

## M22 · HR helpdesk and grievance management

P12 · Requires M04, M25. Confidential cases remain hidden from unassigned staff. [Implementation and limits](docs/PORTALS.md).

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F22-01|Employee support tickets.|Partial|Verify employee support tickets against the approved business fixture and reject out-of-scope access|T22-01|
|F22-02|Ticket categories.|Partial|Verify ticket categories against the approved business fixture and reject out-of-scope access|T22-02|
|F22-03|Priority levels.|Partial|Verify priority levels against the approved business fixture and reject out-of-scope access|T22-03|
|F22-04|HR representative assignment.|Partial|One valid request persists once and duplicate input cannot double-post|T22-04|
|F22-05|Internal comments.|Partial|Verify internal comments against the approved business fixture and reject out-of-scope access|T22-05|
|F22-06|Employee-visible replies.|Partial|Verify employee-visible replies against the approved business fixture and reject out-of-scope access|T22-06|
|F22-07|File attachments.|Partial|Verify file attachments against the approved business fixture and reject out-of-scope access|T22-07|
|F22-08|Ticket escalation.|Partial|Only eligible actors advance the task once with a recorded decision|T22-08|
|F22-09|SLA tracking.|Partial|Current state and event order match the seeded timeline|T22-09|
|F22-10|Ticket resolution.|Partial|Verify ticket resolution against the approved business fixture and reject out-of-scope access|T22-10|
|F22-11|Employee satisfaction feedback.|Partial|Verify employee satisfaction feedback against the approved business fixture and reject out-of-scope access|T22-11|
|F22-12|Confidential grievance reporting.|Partial|Counts and visible fields match the authorized fixture across pages|T22-12|
|F22-13|Restricted access to sensitive complaints.|Partial|Valid grant succeeds and invalid or revoked credentials fail|T22-13|
|F22-14|Anonymous reporting where appropriate.|Disabled by request|Counts and visible fields match the authorized fixture across pages|T22-14|
|F22-15|Ticket analytics.|Partial|Counts and visible fields match the authorized fixture across pages|T22-15|

## M23 · Employee engagement

P12 · Requires M04, M26. Published results respect audience and anonymity thresholds. [Implementation and limits](docs/PORTALS.md).

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F23-01|Company announcements.|Partial|Only eligible recipients receive the intended event once|T23-01|
|F23-02|Employee surveys.|Partial|Verify employee surveys against the approved business fixture and reject out-of-scope access|T23-02|
|F23-03|Anonymous feedback.|Partial|Verify anonymous feedback against the approved business fixture and reject out-of-scope access|T23-03|
|F23-04|Employee recognition.|Partial|Verify employee recognition against the approved business fixture and reject out-of-scope access|T23-04|
|F23-05|Rewards and appreciation.|Partial|Verify rewards and appreciation against the approved business fixture and reject out-of-scope access|T23-05|
|F23-06|Birthday and anniversary reminders.|Planned|Only eligible recipients receive the intended event once|T23-06|
|F23-07|Company events.|Partial|Verify company events against the approved business fixture and reject out-of-scope access|T23-07|
|F23-08|Employee polls.|Partial|Verify employee polls against the approved business fixture and reject out-of-scope access|T23-08|
|F23-09|Employee engagement analytics.|Partial|Counts and visible fields match the authorized fixture across pages|T23-09|
|F23-10|Internal knowledge base.|Partial|Verify internal knowledge base against the approved business fixture and reject out-of-scope access|T23-10|

## M24 · Offboarding and separation

P13 · Requires M04, M12, M20, M25. Access stops at the authorized exit time even on worker retry. [Implementation and limits](docs/LIFECYCLE.md).

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F24-01|Resignation submission.|Partial|One valid request persists once and duplicate input cannot double-post|T24-01|
|F24-02|Resignation approval.|Partial|Only eligible actors advance the task once with a recorded decision|T24-02|
|F24-03|Notice period calculation.|Partial|Match approved boundary examples and reject invalid inputs|T24-03|
|F24-04|Notice period waiver.|Partial|Verify notice period waiver against the approved business fixture and reject out-of-scope access|T24-04|
|F24-05|Exit interview.|Partial|Verify exit interview against the approved business fixture and reject out-of-scope access|T24-05|
|F24-06|Knowledge transfer checklist.|Partial|Verify knowledge transfer checklist against the approved business fixture and reject out-of-scope access|T24-06|
|F24-07|Asset return.|Partial|Verify asset return against the approved business fixture and reject out-of-scope access|T24-07|
|F24-08|Department clearance.|Partial|Verify department clearance against the approved business fixture and reject out-of-scope access|T24-08|
|F24-09|Finance clearance.|Partial|Verify finance clearance against the approved business fixture and reject out-of-scope access|T24-09|
|F24-10|IT account deactivation.|Partial|Verify it account deactivation against the approved business fixture and reject out-of-scope access|T24-10|
|F24-11|Full and final settlement.|Partial|Verify full and final settlement against the approved business fixture and reject out-of-scope access|T24-11|
|F24-12|Leave encashment.|Partial|Verify leave encashment against the approved business fixture and reject out-of-scope access|T24-12|
|F24-13|Experience letter generation.|Partial|Verify experience letter generation against the approved business fixture and reject out-of-scope access|T24-13|
|F24-14|Relieving letter generation.|Partial|Verify relieving letter generation against the approved business fixture and reject out-of-scope access|T24-14|
|F24-15|Employee data archiving.|Partial|Verify employee data archiving against the approved business fixture and reject out-of-scope access|T24-15|
|F24-16|Rehire eligibility tracking.|Partial|Current state and event order match the seeded timeline|T24-16|

## M25 · Workflow and approval engine

P04 · Requires M02, M03. Version-pinned tasks close once under competing decisions.

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F25-01|Single-level approvals.|Partial|Only eligible actors advance the task once with a recorded decision|T25-01|
|F25-02|Multi-level approvals.|Partial|Only eligible actors advance the task once with a recorded decision|T25-02|
|F25-03|Sequential and parallel approvals.|Partial|Only eligible actors advance the task once with a recorded decision|T25-03|
|F25-04|Conditional approval rules.|Partial|Only eligible actors advance the task once with a recorded decision|T25-04|
|F25-05|Department-based routing.|Partial|Verify department-based routing against the approved business fixture and reject out-of-scope access|T25-05|
|F25-06|Role-based routing.|Partial|Valid grant succeeds and invalid or revoked credentials fail|T25-06|
|F25-07|Amount-based approval thresholds.|Partial|Only eligible actors advance the task once with a recorded decision|T25-07|
|F25-08|Approval delegation.|Partial|Only eligible actors advance the task once with a recorded decision|T25-08|
|F25-09|Escalation rules.|Partial|Only eligible actors advance the task once with a recorded decision|T25-09|
|F25-10|Approval deadlines.|Partial|Only eligible actors advance the task once with a recorded decision|T25-10|
|F25-11|Automatic reminders.|Partial|Only eligible recipients receive the intended event once|T25-11|
|F25-12|Approval comments.|Partial|Only eligible actors advance the task once with a recorded decision|T25-12|
|F25-13|Request cancellation.|Partial|Verify request cancellation against the approved business fixture and reject out-of-scope access|T25-13|
|F25-14|Approval history.|Partial|Counts and visible fields match the authorized fixture across pages|T25-14|
|F25-15|Versioned workflow definitions.|Partial|Verify versioned workflow definitions against the approved business fixture and reject out-of-scope access|T25-15|

## M26 · Notification and communication engine

P04 · Requires M02. A provider retry cannot repeat the source transaction.

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F26-01|In-app notifications.|Partial|Only eligible recipients receive the intended event once|T26-01|
|F26-02|Email notifications.|Partial|Only eligible recipients receive the intended event once|T26-02|
|F26-03|Web push notifications.|Planned|Only eligible recipients receive the intended event once|T26-03|
|F26-04|Optional SMS integration.|External|Provider fixture reconciles after timeout and replay|T26-04|
|F26-05|Optional WhatsApp Business integration.|External|Provider fixture reconciles after timeout and replay|T26-05|
|F26-06|Notification preferences.|Partial|Only eligible recipients receive the intended event once|T26-06|
|F26-07|Notification templates.|Partial|Only eligible recipients receive the intended event once|T26-07|
|F26-08|Scheduled notifications.|Partial|Only eligible recipients receive the intended event once|T26-08|
|F26-09|Bulk announcements.|Partial|Invalid rows have indexed errors and retries create no duplicates|T26-09|
|F26-10|Retry mechanism.|Partial|Verify retry mechanism against the approved business fixture and reject out-of-scope access|T26-10|
|F26-11|Failed notification tracking.|Partial|Only eligible recipients receive the intended event once|T26-11|
|F26-12|Notification delivery history.|Partial|Counts and visible fields match the authorized fixture across pages|T26-12|
|F26-13|Read and unread status.|Partial|Current state and event order match the seeded timeline|T26-13|
|F26-14|Real-time notification updates.|Partial|Only eligible recipients receive the intended event once|T26-14|
|F26-15|Duplicate notification prevention.|Partial|Only eligible recipients receive the intended event once|T26-15|

## M27 · Analytics and business intelligence

P14 · Requires M04, M31. Export counts match scoped results for the same snapshot. [Implementation and limits](docs/ANALYTICS.md).

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F27-01|Employee headcount.|Partial|Verify employee headcount against the approved business fixture and reject out-of-scope access|T27-01|
|F27-02|Department distribution.|Partial|Verify department distribution against the approved business fixture and reject out-of-scope access|T27-02|
|F27-03|Employee turnover.|Partial|Verify employee turnover against the approved business fixture and reject out-of-scope access|T27-03|
|F27-04|Employee retention.|Partial|Verify employee retention against the approved business fixture and reject out-of-scope access|T27-04|
|F27-05|Attrition trends.|Partial|Verify attrition trends against the approved business fixture and reject out-of-scope access|T27-05|
|F27-06|Attendance percentage.|Partial|Verify attendance percentage against the approved business fixture and reject out-of-scope access|T27-06|
|F27-07|Absenteeism reports.|Partial|Counts and visible fields match the authorized fixture across pages|T27-07|
|F27-08|Overtime reports.|Partial|Counts and visible fields match the authorized fixture across pages|T27-08|
|F27-09|Leave utilization.|Partial|Verify leave utilization against the approved business fixture and reject out-of-scope access|T27-09|
|F27-10|Payroll expenses.|Partial|Verify payroll expenses against the approved business fixture and reject out-of-scope access|T27-10|
|F27-11|Recruitment funnel.|Partial|Verify recruitment funnel against the approved business fixture and reject out-of-scope access|T27-11|
|F27-12|Time to hire.|Partial|Verify time to hire against the approved business fixture and reject out-of-scope access|T27-12|
|F27-13|Offer acceptance rate.|Partial|Verify offer acceptance rate against the approved business fixture and reject out-of-scope access|T27-13|
|F27-14|Employee performance distribution.|Partial|Verify employee performance distribution against the approved business fixture and reject out-of-scope access|T27-14|
|F27-15|Training completion.|Partial|Verify training completion against the approved business fixture and reject out-of-scope access|T27-15|
|F27-16|Expense reports.|Partial|Counts and visible fields match the authorized fixture across pages|T27-16|
|F27-17|Workforce utilization.|Partial|Verify workforce utilization against the approved business fixture and reject out-of-scope access|T27-17|
|F27-18|Custom date filters.|Partial|Counts and visible fields match the authorized fixture across pages|T27-18|
|F27-19|Department and branch filters.|Partial|Counts and visible fields match the authorized fixture across pages|T27-19|
|F27-20|CSV, Excel and PDF exports.|Partial|Counts and visible fields match the authorized fixture across pages|T27-20|
|F27-21|Scheduled report delivery.|Partial|Counts and visible fields match the authorized fixture across pages|T27-21|
|F27-22|Role-restricted analytics.|Partial|Counts and visible fields match the authorized fixture across pages|T27-22|

## M28 · Benefits management

P13 · Requires M04, M25. Enrollment respects coverage dates and eligibility. [Implementation and limits](docs/LIFECYCLE.md).

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F28-01|Health insurance enrollment.|Partial|One valid request persists once and duplicate input cannot double-post|T28-01|
|F28-02|Employee dependent information.|Partial|Verify employee dependent information against the approved business fixture and reject out-of-scope access|T28-02|
|F28-03|Benefit eligibility.|Partial|Verify benefit eligibility against the approved business fixture and reject out-of-scope access|T28-03|
|F28-04|Insurance document management.|Planned|Verify insurance document management against the approved business fixture and reject out-of-scope access|T28-04|
|F28-05|Employee benefit selection.|Partial|Verify employee benefit selection against the approved business fixture and reject out-of-scope access|T28-05|
|F28-06|Flexible benefit plans.|Partial|Verify flexible benefit plans against the approved business fixture and reject out-of-scope access|T28-06|
|F28-07|Benefit reimbursement.|Planned|Verify benefit reimbursement against the approved business fixture and reject out-of-scope access|T28-07|
|F28-08|Enrollment periods.|Partial|One valid request persists once and duplicate input cannot double-post|T28-08|
|F28-09|Benefit deduction integration.|Planned|Match approved boundary examples and reject invalid inputs|T28-09|
|F28-10|Benefit reports.|Partial|Counts and visible fields match the authorized fixture across pages|T28-10|

## M29 · Workforce planning and succession

P13 · Requires M04, M14. Unpublished succession plans remain invisible to subjects. [Implementation and limits](docs/LIFECYCLE.md).

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F29-01|Headcount planning.|Partial|Verify headcount planning against the approved business fixture and reject out-of-scope access|T29-01|
|F29-02|Department staffing budgets.|Partial|Verify department staffing budgets against the approved business fixture and reject out-of-scope access|T29-02|
|F29-03|Position management.|Partial|Verify position management against the approved business fixture and reject out-of-scope access|T29-03|
|F29-04|Vacancy tracking.|Partial|Current state and event order match the seeded timeline|T29-04|
|F29-05|Future hiring forecasts.|Partial|Verify future hiring forecasts against the approved business fixture and reject out-of-scope access|T29-05|
|F29-06|Employee skill inventories.|Partial|Verify employee skill inventories against the approved business fixture and reject out-of-scope access|T29-06|
|F29-07|Succession planning.|Partial|Verify succession planning against the approved business fixture and reject out-of-scope access|T29-07|
|F29-08|Critical position identification.|Partial|Verify critical position identification against the approved business fixture and reject out-of-scope access|T29-08|
|F29-09|Internal mobility.|Partial|Verify internal mobility against the approved business fixture and reject out-of-scope access|T29-09|
|F29-10|Workforce planning reports.|Partial|Counts and visible fields match the authorized fixture across pages|T29-10|

## M30 · Integrations and developer platform

P16 · Requires M02, M26, M31. Duplicate delivery produces one external effect or enters reconciliation. [Local evaluation](docs/INTEGRATIONS.md). External AI disabled.

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F30-01|Versioned REST APIs.|Partial|Verify versioned rest apis against the approved business fixture and reject out-of-scope access|T30-01|
|F30-02|API documentation.|Partial|Verify api documentation against the approved business fixture and reject out-of-scope access|T30-02|
|F30-03|Scoped API keys.|Partial|Verify scoped api keys against the approved business fixture and reject out-of-scope access|T30-03|
|F30-04|Outbound webhooks.|Partial|Provider fixture reconciles after timeout and replay|T30-04|
|F30-05|Webhook signature verification.|Partial|Provider fixture reconciles after timeout and replay|T30-05|
|F30-06|Webhook retries.|Partial|Provider fixture reconciles after timeout and replay|T30-06|
|F30-07|Google Workspace integration.|External|Provider fixture reconciles after timeout and replay|T30-07|
|F30-08|Microsoft 365 integration.|External|Provider fixture reconciles after timeout and replay|T30-08|
|F30-09|Slack and Teams integration.|External|Provider fixture reconciles after timeout and replay|T30-09|
|F30-10|Biometric device adapters.|External|Verify biometric device adapters against the approved business fixture and reject out-of-scope access|T30-10|
|F30-11|Accounting software adapters.|Planned|Verify accounting software adapters against the approved business fixture and reject out-of-scope access|T30-11|
|F30-12|Payment gateway adapters.|External|Match approved boundary examples and reject invalid inputs|T30-12|
|F30-13|Calendar integration.|External|Provider fixture reconciles after timeout and replay|T30-13|
|F30-14|Integration health monitoring.|Partial|Provider fixture reconciles after timeout and replay|T30-14|
|F30-15|Data import and export.|Planned|Counts and visible fields match the authorized fixture across pages|T30-15|
|F30-16|Integration configuration management.|Partial|Saved changes affect only the intended scope and version|T30-16|

## M31 · Security, privacy and audit management

F31-02 · Shared startup on Neon development passed the restricted-role and RLS startup checks. V37 validation and both health probes passed. Cross-tenant workflows and live email remain unverified.

F31-07 · SMTP login and sender are separate. Mocked sender tests passed. Live delivery and provider verification remain open.

F31-07 · [Development launcher](docs/SHARED.md) checks credential separation, endpoint pinning, required SMTP settings and V37 validation. Local verification only.

F31-02 · The local V37 runner verified the effective UPDATE inventory with the restricted login and refused a second application. Neon development applied V37 and validated all 37 migrations. The restricted login verified 185 writable columns, zero protected column updates and zero table-wide UPDATE grants.

F31-02 · [Shared V37](docs/SHARED.md) passed local grant, denial, upgrade and rollback checks. No table-wide UPDATE grants remained for the runtime role in the local fixture.

F31-02 historical V36 development inventory matched all 79 expected RLS flags across 89 public tables. All 79 expected FORCE RLS flags were verified on Neon development. All 79 isolated policy definitions matched the migration filters for USING and WITH CHECK. All 200 observed direct table grants matched migration table names and privileges. All 75 column-specific UPDATE entries on 17 tables matched the migrations. V37 supersedes the UPDATE counts above. Cross-tenant application behavior still needs testing on Neon.

Development branch evidence for F31-02 covers Flyway V1–V36 application and validation. Runtime isolation on Neon remains unverified.

The Neon development login has been verified separately from database grants and tenant policy tests. F31-07 covers [local secret generation and configuration](docs/DEPLOYMENT.md). Local and remote database credentials can be separated using LOCAL_DATABASE_PASSWORD. Managed rotation and production secret storage remain outstanding.

P02 · Requires foundation. Denied access is traceable without storing sensitive payloads. [Phase 17 evidence and open gates](docs/QUALITY.md).

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F31-01|Organization-level data isolation.|Partial|Verify organization-level data isolation against the approved business fixture and reject out-of-scope access|T31-01|
|F31-02|Database-level tenant safeguards.|Local pass|Verify database-level tenant safeguards against the approved business fixture and reject out-of-scope access|T31-02|
|F31-03|Encryption in transit.|Partial|Verify encryption in transit against the approved business fixture and reject out-of-scope access|T31-03|
|F31-04|Encryption at rest.|Planned|Verify encryption at rest against the approved business fixture and reject out-of-scope access|T31-04|
|F31-05|Sensitive field encryption where required.|Partial|Verify sensitive field encryption where required against the approved business fixture and reject out-of-scope access|T31-05|
|F31-06|Password hashing.|Pilot|Valid grant succeeds and invalid or revoked credentials fail|T31-06|
|F31-07|Secure secret management.|Partial|Verify secure secret management against the approved business fixture and reject out-of-scope access|T31-07|
|F31-08|API rate limiting.|Partial|Verify api rate limiting against the approved business fixture and reject out-of-scope access|T31-08|
|F31-09|Security event logging.|Partial|Verify security event logging against the approved business fixture and reject out-of-scope access|T31-09|
|F31-10|Append-only audit records.|Local pass|Verify append-only audit records against the approved business fixture and reject out-of-scope access|T31-10|
|F31-11|Employee data access logs.|Planned|Valid grant succeeds and invalid or revoked credentials fail|T31-11|
|F31-12|Payroll access logs.|Planned|Valid grant succeeds and invalid or revoked credentials fail|T31-12|
|F31-13|Configurable data retention.|Planned|Verify configurable data retention against the approved business fixture and reject out-of-scope access|T31-13|
|F31-14|Employee data export requests.|Planned|Counts and visible fields match the authorized fixture across pages|T31-14|
|F31-15|Privacy request management.|Planned|Verify privacy request management against the approved business fixture and reject out-of-scope access|T31-15|
|F31-16|Consent and policy acknowledgement where applicable.|Partial|Saved changes affect only the intended scope and version|T31-16|
|F31-17|Secure file access.|Partial|Valid grant succeeds and invalid or revoked credentials fail|T31-17|
|F31-18|Malware scanning.|Partial|Verify malware scanning against the approved business fixture and reject out-of-scope access|T31-18|
|F31-19|Backup and restoration.|Partial|Verify backup and restoration against the approved business fixture and reject out-of-scope access|T31-19|
|F31-20|Disaster recovery.|Planned|Verify disaster recovery against the approved business fixture and reject out-of-scope access|T31-20|
|F31-21|Security incident management.|Planned|Verify security incident management against the approved business fixture and reject out-of-scope access|T31-21|
|F31-22|Dependency vulnerability scanning.|Partial|Verify dependency vulnerability scanning against the approved business fixture and reject out-of-scope access|T31-22|

## M32 · AI-assisted HR features (optional)

P16 · Requires M30, M31. Generated suggestions never directly change employment or compensation. [Local evaluation](docs/INTEGRATIONS.md). External AI disabled.

|ID|Requirement|Status|Acceptance check|Planned test|
|---|---|---|---|---|
|F32-01|HR policy question-answering chatbot.|Optional|Saved changes affect only the intended scope and version|T32-01|
|F32-02|Job description drafting.|Optional|Verify job description drafting against the approved business fixture and reject out-of-scope access|T32-02|
|F32-03|Interview question generation.|Optional|Verify interview question generation against the approved business fixture and reject out-of-scope access|T32-03|
|F32-04|Employee feedback summarization.|Optional|Verify employee feedback summarization against the approved business fixture and reject out-of-scope access|T32-04|
|F32-05|Training recommendations.|Optional|Verify training recommendations against the approved business fixture and reject out-of-scope access|T32-05|
|F32-06|Recruitment document summarization.|Optional|Verify recruitment document summarization against the approved business fixture and reject out-of-scope access|T32-06|
|F32-07|Natural-language report queries.|Optional|Counts and visible fields match the authorized fixture across pages|T32-07|
|F32-08|HR document search using RAG.|Optional|Counts and visible fields match the authorized fixture across pages|T32-08|
|F32-09|Automated report summaries.|Optional|Counts and visible fields match the authorized fixture across pages|T32-09|

## Role contracts

|ID|Scope|Status|Depends on|Acceptance|Planned test|
|---|---|---|---|---|---|
|R01|Platform Super Admin|Planned|P02|Manages the complete SaaS platform|TR01|
|R02|Organization Owner|Planned|P02|Controls company account and subscription|TR02|
|R03|Company Admin|Planned|P02|Manages organization configuration|TR03|
|R04|HR Admin|Planned|P02|Controls HR operations|TR04|
|R05|HR Executive|Planned|P02|Manages employee workflows|TR05|
|R06|Recruiter|Planned|P02|Manages hiring and assessments|TR06|
|R07|Finance Manager|Planned|P02|Manages payroll and financial approvals|TR07|
|R08|Department Manager|Planned|P02|Manages department employees|TR08|
|R09|Team Leader|Planned|P02|Manages team activities|TR09|
|R10|Employee|Planned|P02|Uses employee self-service|TR10|
|R11|Candidate|Planned|P02|Uses recruitment portal|TR11|
|R12|Auditor|Planned|P02|Restricted read-only access|TR12|
|R13|Custom Role|Planned|P02|Organization-defined permissions|TR13|

## Failure scenarios

|ID|Scope|Status|Depends on|Acceptance|Planned test|
|---|---|---|---|---|---|
|B01|Employee clicks check-in twice|Local pass|P17|Prevent duplicate attendance sessions|TB01|
|B02|Two managers approve the same leave|Partial|P17|Deduct leave balance only once|TB02|
|B03|Employee applies for overlapping leave|Local pass|P17|Reject conflicting dates|TB03|
|B04|Employee works overnight|Local pass|P17|Calculate attendance across date boundaries|TB04|
|B05|Candidate conversion fails halfway|Partial|P17|Roll back incomplete employee creation|TB05|
|B06|Payroll is generated twice|Partial|P17|Prevent duplicate finalized payroll|TB06|
|B07|Salary changes after payroll finalization|Planned|P17|Create an adjustment instead of overwriting history|TB07|
|B08|Email provider fails|Planned|P17|Retry notification without repeating business operation|TB08|
|B09|Employee changes an API resource ID|Partial|P17|Reject unauthorized resource access|TB09|
|B10|Company A requests Company B's data|Partial|P17|Deny access and record relevant security event|TB10|
|B11|Payment webhook arrives multiple times|Planned|P17|Process the payment event idempotently|TB11|
|B12|Employee resigns|Partial|P17|Revoke access according to approved separation policy|TB12|
|B13|Manager is unavailable|Planned|P17|Route approval through authorized delegation|TB13|
|B14|Company changes a leave policy|Planned|P17|Preserve historical calculations and policy versions|TB14|
|B15|Employee uploads a malicious file|Partial|P17|Quarantine or reject the file|TB15|
|B16|Database connection fails|Planned|P17|Return controlled errors and preserve consistency|TB16|
|B17|Redis becomes unavailable|Planned|P17|Preserve authoritative data and degrade safely where possible|TB17|
|B18|Background worker crashes|Partial|P17|Recover unfinished jobs without duplicate effects|TB18|
|B19|Company subscription expires|Local pass|P17|Apply documented entitlement and grace-period rules|TB19|
|B20|Application deployment fails|Partial|P17|Restore service using a tested rollback procedure|TB20|

## Release targets

|ID|Scope|Status|Depends on|Acceptance|Planned test|
|---|---|---|---|---|---|
|Q01|API performance|Partial|P18|p95 below 300 ms for selected normal CRUD endpoints under agreed load|TQ01|
|Q02|Availability|Partial|P18|Initial 99.9% service availability objective|TQ02|
|Q03|Critical security tests|Partial|P18|All passing|TQ03|
|Q04|Tenant isolation tests|Partial|P18|All passing|TQ04|
|Q05|Critical business workflow tests|Partial|P18|All passing|TQ05|
|Q06|Unit test coverage|Planned|P18|Target 80% or higher for critical domain logic|TQ06|
|Q07|Critical vulnerabilities|Partial|P18|Zero unresolved known critical vulnerabilities|TQ07|
|Q08|Database backups|Partial|P18|Automated and monitored|TQ08|
|Q09|Recovery point objective|Partial|P18|Target 1 hour or better|TQ09|
|Q10|Recovery time objective|Partial|P18|Target 4 hours or better|TQ10|
|Q11|Accessibility|Partial|P18|WCAG 2.2 AA target|TQ11|
|Q12|Financial calculations|Planned|P18|Independently verified|TQ12|
|Q13|Privacy and compliance|Planned|P18|Reviewed before commercial release|TQ13|
|Q14|Deployment rollback|Partial|P18|Tested|TQ14|
|Q15|Monitoring and alerting|Partial|P18|Operational|TQ15|
|Q16|External integrations|Partial|P18|Verified in applicable environments|TQ16|

## Cross-cutting engineering requirements

The referenced sections of docs/MASTER_PROMPT.md define the full contract for each group. Test IDs below are planned evidence.

|ID|Scope|Status|Depends on|Acceptance|Planned test|
|---|---|---|---|---|---|
|N01|§3 Toolchains and compatibility|Local pass|P01|Clean builds reproduce pinned dependency graph and wrapper checksums|TN01|
|N02|§4 Package boundaries|Local pass|P01|Architecture test rejects cycles and private repository imports|TN02|
|N03|§4 Transactional outbox|Partial|P04|Rollback emits nothing and replay produces one receipt per consumer|TN03|
|N04|§5 Tenant verification|Local pass|P02|Pool reuse after rollback, forged workspace IDs and revoked grants disclose zero rows|TN04|
|N05|§5 Indirect tenant surfaces|Partial|P02|Files, caches, background tasks, exports and search pass isolation suite|TN05|
|N06|§7 Data integrity|Partial|P02|Flyway upgrade and fresh install agree. Composite references reject foreign tenants|TN06|
|N07|§7 Time and money|Partial|P03|Local day boundaries and decimal precision match reviewed fixtures|TN07|
|N08|§7 Read performance|Partial|P03|Bounded pages have stable sort order and constant query count as page size grows|TN08|
|N09|§8 REST conventions|Partial|P01|OpenAPI contracts match DTOs, validation, request IDs, pagination and problem details|TN09|
|N10|§8 Idempotency|Partial|P04|Identical keys replay the authorized response and altered input returns conflict|TN10|
|N11|§9 Browser security|Partial|P02|Cross-origin writes fail, headers match policy and persistent storage contains no long-lived token|TN11|
|N12|§9 Secret handling|Partial|P01|Missing required credentials prevent startup. Logs and scans contain no secrets|TN12|
|N13|§10 Workflow consistency|Partial|P04|Reject stale decisions, invalid transitions and duplicate effects after retry|TN13|
|N14|§11 Payroll separation|Review|P09|Simulation cannot finalize and no unverified rule enters a live run|TN14|
|N15|§12 Layout and accessibility|Partial|P01|Role navigation, navy palette, both themes and keyboard flows pass at three widths|TN15|
|N16|§12 Page states|Partial|P01|Each route exercises loading, empty, success, validation, failure and denial with real APIs|TN16|
|N17|§13 Quality gates|Partial|P17|CI records unit, database, authorization, component, browser, concurrency and load evidence|TN17|
|N18|§14 Operations|Partial|P18|Health probes, alerts, trace correlation, scans, backup and rollback drills produce reviewable evidence|TN18|
|N19|§15–17 Delivery discipline|Planned|P00|Every phase has a scoped report and updated matrix before the next phase begins|TN19|
|N20|Product specification · international PWA|Partial|P01|Locale, zone and currency switch correctly. Offline cache excludes private content|TN20|


### Phase 1 evidence

Local pass covers the clean staged-source build and the two package rules. Partial indicates remaining acceptance scope. N09 covers the directory cursor contract and selected problem responses. N12 covers profile checks, with hosted scanning pending. N15 covers theme and keyboard smoke at three widths, with full accessibility and permission combinations pending. N16 retains existing route states without comprehensive error injection. N20 covers localized formatting, display-zone controls and a public-only offline cache. Live currency configuration and organization time zones require the future organization model. See [progress](PROGRESS.md) for execution details.

### Phase 2 evidence

SharedTest exercises the opt-in shared profile only. Local pass refers to tested operations with synthetic records. Email activation and recovery used a captured message. Authenticator enrollment is optional. Access tokens are JWTs and refresh credentials are opaque. Role grants are fixed defaults. Current browser exports derive from scoped workspace results. Support, private files, shared caches and background jobs remain outside verified coverage. See [shared-mode limits](docs/SHARED.md).

### Phase 3 evidence

Partial indicates implemented behavior with outstanding acceptance criteria. The [workforce guide](docs/WORKFORCE.md) describes the tested subset and remaining limitations. Browser coverage includes office settings, import, assignment and reporting navigation. Java coverage includes cycles, approval permissions, rollback, import retry and shared-company isolation. N07 includes decimal salary records and stored settings. N08 includes capped history results. Day boundaries and large-directory query budgets remain unverified.

### Phase 4 evidence

Partial records local coverage of standalone approval requests and in-app delivery. Tests exercise pinned versions, parallel votes and replay, expiry, cancellation, threshold routing, scheduled reads and company isolation. The outbox uses unique recipient events and attempts. Tests use intercepted SMTP with retry and ambiguous outcomes. Live provider delivery, configurable templates, push transport, load testing and automatic module execution remain open. See [operations and limits](docs/APPROVALS.md) and [test results](PROGRESS.md).

### Phase 5 evidence

Partial indicates a local implementation with outstanding acceptance criteria. M05 includes text résumé import, a consent-based pool, agency records, configurable selection requirements, panel text, one scorecard per round and one offer per application. M06 uses reusable whole tests, section labels, shuffled questions, fixed deadlines and manual review of coding answers. The [hiring guide](docs/RECRUITMENT.md) lists outstanding controls. See [progress](PROGRESS.md) for browser, concurrency, negative and isolation test results.

### Phase 6 evidence

Partial indicates local coverage of the document lifecycle, departmental joining plans and transactionally linked hires. A clean scanner verdict is required for uploads to reach review. The tested storage path uses database bytes and a simulated scanner. Archived data is retained. Acknowledgements and witnessed acceptance do not provide third-party signatures. See [operations](docs/JOINING.md) for service requirements and [test evidence](PROGRESS.md) for remaining gates.
