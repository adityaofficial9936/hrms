# Phase 13 · Offboarding, benefits and workforce planning

Use synthetic records. The local demo offers three pages under Operations.

## Offboarding

Employees request a last working day and can withdraw a pending request. A different administrator can decline or schedule it after direct reports have been reassigned. Confirm any earlier date with the employee before scheduling. The screen shows elapsed calendar days from submission to the agreed last day. This is a descriptive count with no statutory minimum. There is no automated notice penalty or payroll calculation.

Scheduling fixes the cutoff at the start of the next day in the company time zone. Access checks compare the stored instant against database time independently of clearance. Shared authorization checks the current company. Other memberships remain separate. Scheduling is final in this pilot. Existing in-flight work, previously downloaded files, external systems and devices are outside this check.

Before cutoff the employee can record handover and interview feedback. After cutoff an administrator may record a verified handover if one is missing. Administrators attest department and finance clearances, including manual settlement and leave encashment simulation amounts. These figures never enter payroll or send money. Return or transfer equipment through Assets. Resolve incident holds and reassign any remaining reports. Archiving checks clearance again, records rehire eligibility and disables the employee and shared membership. Until archival some legacy active-staff lists may still include the employee. Archival retains the original records. The two letter drafts use current profile details and require verification before issue.

## Benefits

HR and administrators publish a plan name, eligibility by employment type, enrollment window, coverage dates and monthly estimate in company currency. Employees select a plan once and supply only the dependent count. Enrollment dates are inclusive in company time. Coverage starts on or after enrollment closes. The employee must join by coverage start and cannot have a scheduled departure before then. Overlapping selections of the same plan name are rejected. Staff see aggregate plan counts and their own elections. There is no insurer connection, dependent identity storage, automatic termination of existing coverage, insurance file workflow, reimbursement or payroll deduction.

## Workforce planning

HR and administrators create department and job-title targets by forecast date, planned seats and total budget. Projected staffing counts active matching employees joined by that date and excludes scheduled departures before it. Vacancies are the positive difference between planned and projected headcount. Training skills come from completed courses. They are not proficiency ratings. Internal roles opens the existing mobility page.

Only an administrator can create a private nomination for a critical target. Self-nomination is blocked. Only its creator with current administrator access can retrieve it through the API. No candidate notification, ranking, automated employment decision or publication occurs. Other staff can see the staffing target. Database operator access still requires production controls.

## Verification

V29 creates five business tables. Shared V30 adds tenant keys, composite references, forced policies, scoped uniqueness and grants. The application checks 69 protected tables. Restore the matching application and database backup together. Use web/lifecycle-check.mjs with LIFECYCLE_TEST_URL set to http://127.0.0.1:18095/ only on a disposable demo. The test creates synthetic accounts and schedules an exit.
