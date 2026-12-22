# Phase 14 · Analytics

Use synthetic data. In **Reports → Analytics**, choose a date range of up to 366 calendar days ending no later than today in the organization time zone. Optionally select department and office. Generate a report to capture a consistent database view. The title and timestamps identify the displayed snapshot even when the filter inputs change.

HR and administrators can generate and reopen their own aggregates. Only administrators can see simulated payroll totals, export analytics or enable daily delivery. Shared mode checks analytics.view and, for administrators, analytics.export and payroll.generate. Every read and download checks the current role, owner, company, payroll visibility and expiry. An administrator demoted to HR cannot retrieve prior privileged reports. The pre-existing Workspace downloads, payroll and module pages retain their separate, broader pilot permissions. The analytics restriction is not a global export control.

## Reading the metrics

- Opening headcount counts people employed before the first day. Closing headcount includes hires through the end date and excludes exits on or before it. Turnover divides exits by the average of those counts. Retention divides opening employees still present at close by opening headcount. Attrition shows recorded last days by month. Today's results include scheduled departures effective at the end of today.
- Current department and office assignments apply retrospectively. Directly disabled staff without dated exit records are excluded. Historical transfers, deleted data and incomplete records may change subsequent calculations. Reports preserve what was known at capture.
- Attendance counts distinct employee and roster date pairs with an attendance record, divided by distinct scheduled pairs. Missing records can include leave and unfinished days. Multiple roster revisions count once. Overtime sums recorded extra minutes. Approved leave counts the full duration of requests starting in the interval, with the legacy 480-minute day fallback.
- Utilization is billable minutes divided by all approved project minutes. Expense totals use incurred date and payment state at capture, grouped by original currency. Gross simulated payroll sums basic and allowances for every INR pilot payroll month touched by the dates. It excludes separate locked previews and is not an accounting statement.
- Recruitment uses applications received in the interval, current stage, current accepted versus accepted and declined decisions, and elapsed days from application to hire. Undated applications are omitted. The job department filter applies. Office filtering omits hiring because locations are not linked to offices.
- Published appraisals are grouped by rating and scale. Completion counts courses due in the period and completed by its end, divided by courses due. Missing denominators produce a dash. A missing group supplies no row. Small groups are not suppressed, so restrict pilot access and review inference risk before real use.

## Delivery and exports

Saved reports shows up to 30 recent snapshots per owner. Daily delivery is opt-in. A worker checks every five minutes, captures the previous company day for eligible administrators and records at most one delivery per owner and local day. A delayed worker delivers the latest previous day only. Delivery stays in the app. Snapshots expire after seven days and a worker removes expired rows. Review retention, backups and large-tenant worker capacity before production.

CSV, Excel and Print / PDF always include all snapshot rows regardless of the screen's section selector. CSV quotes fields and neutralizes formula prefixes. XLSX writes text as inline strings and metric values as numbers. Use the print dialog to save PDF. Already downloaded files cannot be revoked. The browser check verifies the preview table and creates a Chrome PDF. It does not test native spreadsheet clients, every printer or PDF accessibility.

V31 adds report_snapshots and report_subscriptions. Shared V32 adds scoped uniqueness, references, permissions and forced row policies. Restore matching application and database backups together. Run web/analytics-check.mjs only against a fresh disposable loopback demo with ANALYTICS_TEST_URL set to http://127.0.0.1:18096/.
