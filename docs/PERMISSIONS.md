# Proposed access model

> Phase 2 adds an opt-in [shared profile](SHARED.md). Its runbook distinguishes the implemented boundaries from the pilot and target design below.

Authorize an action only when account, session, tenant, membership, entitlement, permission, resource relationship and field scope all pass. Re-evaluate after delegation expiry and on delayed work. Reject conflicting duties even when roles overlap.

|Role|Allowed scope|Default restriction|
|---|---|---|
|Platform Super Admin|Tenant lifecycle and service health|No business data without audited support grant|
|Organization Owner|Subscription and delegated administration|No automatic salary access|
|Company Admin|Company settings, sites, roles and memberships|Cannot grant platform privileges|
|HR Admin|Employment policies, authorized HR records and decisions|Cannot approve own request|
|HR Executive|Assigned employee processes|No financial approval|
|Recruiter|Assigned openings, applicants and assessments|No employee bank or payroll fields|
|Finance Manager|Authorized entities and pay periods|Cannot finalize own preparation|
|Department Manager|Effective reports and eligible tasks|No unrelated staff or private documents|
|Team Leader|Assigned team activities|No implied departmental grant|
|Employee|Own profile, requests and published payslips|No direct changes to protected fields|
|Candidate|Own applications, attempts and offers|No internal evaluations|
|Auditor|Time-limited scoped read access|No mutation or implicit export|
|Custom Role|Explicit subset of delegable permissions|Cannot exceed grantor authority|

Pilot ADMIN, HR, RECRUITER, MANAGER and EMPLOYEE are coarse single-company roles. Review each mapping before conversion, especially the existing department-wide manager scope and HR payroll rights. Public careers reads only published vacancies for a verified tenant slug. Public submission derives tenant from the opening.
