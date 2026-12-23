# Delivery plan

P00 through P18 have been authorized for local evaluation. P17 and P18 release gates remain open. No production promotion is authorized. Shared traffic remains blocked pending release evidence. Each row is a separate execution prompt. Read AGENTS.md, inspect the baseline and select matrix IDs for the requested phase. Start from the previous verified milestone. Document changes to data, APIs, permissions and screens. Add negative, concurrent and tenant tests alongside each feature. Run the build, record evidence, reconcile scope, review and commit locally. Report blockers before moving on. A missing provider keeps the affected capability unverified.

|Phase|Instruction and scope|Exit evidence|
|---|---|---|
|00|Inventory the pilot, register all requirements, design boundaries, threats and sequencing.|All feature bullets mapped, graph checked, risks and decisions available for review.|
|01|Preserve existing flows. Add reproducible wrapper, environments, Docker Compose PostgreSQL and Redis, CI, package boundaries, API errors, probes and accessible navy shell.|Clean checkout builds, migrates and starts. Browser smoke passes at three widths. Missing secrets fail safely and demo records stay isolated.|
|02|Build M01 tenant registry, M02 identity and M31 audit core. Migrate every existing path or disable legacy routes for shared tenants. Add RLS, scoped grants, MFA and revocation.|Two-tenant suite passes across pool reuse, jobs, files, caches, public routes, exports and support. No shared deployment before this gate.|
|03|Deliver M03 and M04 organization, hierarchy, policies and employee history.|Assignments reconcile after transfer. Import retry is safe. Restricted fields never enter unauthorized responses.|
|04|Implement M25 versioned workflows and M26 outbox notifications.|Parallel decisions, delegation expiry and provider failure preserve one business result.|
|05|Deliver M05 and M06 recruitment and assessments.|Scope applicant portal by opening. Reject late attempts. Automatic execution stays disabled without sandbox evidence.|
|06|Deliver M21 private documents before M07 onboarding.|Reject quarantined downloads. Race conversion and verify one account and employee link.|
|07|Deliver M11 calendars, M09 shifts then M08 attendance.|Test overnight, zone transitions, offline devices, duplicate punches and cutoff locks.|
|08|Deliver M10 effective leave policies, ledgers, cancellation and approvals.|Race decisions, reconcile ledger and prove old requests retain their policy.|
|09|Deliver M13 verified rule framework and M12 payroll. Keep simulation separate.|Replay golden cases, proration, rounding, arrears and adjustments. Live finalization requires independent approval.|
|10|Deliver M14 performance and M15 learning.|Cycle visibility and evaluator restrictions hold. Course completions survive retries.|
|11|Deliver M18 expenses, M19 project time and M20 assets.|Verify partial reimbursements, locked timesheets and exclusive asset custody.|
|12|Compose M16 and M17 portals, M22 helpdesk and M23 engagement.|Verify role changes, case confidentiality, accessible navigation and survey disclosure limits.|
|13|Deliver M24 exits, M28 benefits and M29 workforce plans.|Test scheduled revocation, coverage changes, asset clearance and restricted succession views.|
|14|Deliver M27 analytics and reporting.|Reconcile reports to source snapshots. Recheck grants at export download.|
|15|Complete M01 subscriptions, support and administration.|Reconcile billing sandbox events and seat changes. Test grace expiry and audited time-limited support.|
|16|Deliver M30 integrations and optional M32 assistance.|Replay signed callbacks, verify revocation and provider outages. Human decision authority remains mandatory.|
|17|Complete M31 privacy and security review, quality, accessibility and load verification.|All critical suites pass. Document independent review, measured performance, scan results and remediation.|
|18|Prepare staged release, monitoring, restore and rollback drills.|Measure Q01–Q16. Obtain explicit approval before deploying or spending. No automatic production promotion.|

## First review decisions

Confirm whether pilot data needs migration, target identity provider and assurance policy, jurisdiction and retention, business calendar and payroll reviewer, expected employee counts and concurrency, hosting region, budget and payment provider. Plan deadlines only after those choices. P01 can establish local reproducibility without purchasing services.
