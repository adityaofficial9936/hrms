# Module boundaries and dependency graph

Edges point from consumer to required prior capability. The foundation supplies shared identifiers, a clock, error contracts and transaction infrastructure. Each package owns its writes. Dependencies use published interfaces or event projections. The phase is the main delivery milestone.

|ID|Package|Domain|Requires|Phase|Integration assertion|
|---|---|---|---|---|---|
|M01|platform|SaaS platform administration|M02, M31|P15|Provision once per owner request and deny suspended writes|
|M02|identity|Authentication and access management|foundation|P02|Revoked membership invalidates the next protected action|
|M03|organization|Organization management|M02|P03|Reject reporting cycles and resolve effective settings by local date|
|M04|people|Employee information management (HRIS)|M03|P03|A transfer preserves prior assignment history and employee identity|
|M05|recruiting|Recruitment and applicant tracking system|M04, M25|P05|One application per opening and candidate survives a retry|
|M06|assessment|Assessment management|M05|P05|A late or repeated submission cannot change the recorded score|
|M07|onboarding|Employee onboarding|M05, M21, M25|P06|Conversion creates one linked employee or rolls back completely|
|M08|attendance|Attendance management|M09, M11|P07|Concurrent punches open one session and preserve elapsed time overnight|
|M09|roster|Shift and roster management|M04, M11|P07|Reject overlapping shifts and preserve published revisions|
|M10|leave|Leave management|M08, M11, M25|P08|A racing decision posts at most one balance movement|
|M11|calendar|Holiday and calendar management|M03|P07|Selected site and local date determine holiday applicability|
|M12|payroll|Payroll management|M08, M10, M13, M25|P09|Finalized amounts stay immutable after a salary change|
|M13|statutory|Statutory compliance and taxation|M04|P09|Missing or unverified rule versions block live calculation|
|M14|performance|Performance management|M04, M25|P10|Only assigned reviewers can submit before the cycle closes|
|M15|learning|Learning and development|M04|P10|Record completion once per learner and course version|
|M16|selfservice|Employee self-service portal|M04, M10, M12|P12|Changing the employee identifier never returns a colleague’s private records|
|M17|manager|Manager self-service portal|M04, M25|P12|Removing a reporting relationship removes team access immediately|
|M18|expenses|Expense and reimbursement management|M04, M21, M25|P11|Approved amount never exceeds the claim and reimbursement posts once|
|M19|projects|Timesheet and project management|M04, M25|P11|Locked entries cannot be changed after approval|
|M20|assets|Asset management|M04|P11|One asset has at most one active custodian|
|M21|documents|Document management|M02, M31|P06|Quarantined objects never receive a download grant|
|M22|helpdesk|HR helpdesk and grievance management|M04, M25|P12|Confidential cases remain hidden from unassigned staff|
|M23|engagement|Employee engagement|M04, M26|P12|Published results respect audience and anonymity thresholds|
|M24|separation|Offboarding and separation|M04, M12, M20, M25|P13|Access stops at the authorized exit time even on worker retry|
|M25|workflow|Workflow and approval engine|M02, M03|P04|Version-pinned tasks close once under competing decisions|
|M26|notifications|Notification and communication engine|M02|P04|A provider retry cannot repeat the source transaction|
|M27|analytics|Analytics and business intelligence|M04, M31|P14|Export counts match scoped results for the same snapshot|
|M28|benefits|Benefits management|M04, M25|P13|Enrollment respects coverage dates and eligibility|
|M29|planning|Workforce planning and succession|M04, M14|P13|Unpublished succession plans remain invisible to subjects|
|M30|integrations|Integrations and developer platform|M02, M26, M31|P16|Duplicate delivery produces one external effect or enters reconciliation|
|M31|audit|Security, privacy and audit management|foundation|P02|Denied access is traceable without storing sensitive payloads|
|M32|assistant|AI-assisted HR features (optional)|M30, M31|P16|Generated suggestions never directly change employment or compensation|
