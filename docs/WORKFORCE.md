# Organization and employee management

Use synthetic records for evaluation. Back up the database before applying Flyway migrations. Keep the previous application and its matching database snapshot together for rollback.

## Configure the company

1. Sign in as an administrator. Open Organization and set the display name, employee ID prefix, currency, time zone, fiscal start month and working days. The prefix applies when new employees join. Existing IDs stay unchanged.
2. Add departments and set parents. Define offices, legal entities, grades, business units and cost centers before assigning them. Designations provide suggestions for titles. Define custom field names before recording values.
3. Open Employees and select a person. Set the assignment, manager, employment type and probation date. Reassign direct reports before deactivating a manager. The server rejects cycles and stale employee revisions. Reload a changed record before retrying.
4. Explore the reporting hierarchy using the visible directory. Reporting relationships do not grant access to private profiles or expand a manager's department scope.

## Import employees

Administrators and HR can import CSV in Employees. Use the exact header, an existing department and ISO dates. The following example assumes an Engineering department.

```csv
name,email,department,title,joined
Alex Example,alex@example.test,Engineering,Developer,2026-01-15
```

Each request accepts up to 500 data records and 250,000 characters. Identical active employee rows are skipped. A conflict or invalid row rolls back the entire batch. Correct the reported record and retry the file. Use employee editing for updates. Imports cannot assign privileged roles or passwords. Imported pilot accounts cannot sign in. Shared accounts follow the activation flow in [shared mode](SHARED.md).

## Private profiles

Employees can submit one pending personal update at a time. A different HR officer or administrator must review it. The last approved submission supplies current contact details, education, skills and previous employment. Employees can read their own records. Administrators and HR can read private profiles within their company. Reads are audited.

Only another authorized officer can append personnel records. HR can add records for ordinary employees. Administrator access is required for privileged targets. Salary revisions store decimal amounts and the company currency. Use only four digits in the bank and ID ending fields. Do not put sensitive identifiers in free text. The profile returns up to 100 history events, 30 submissions and 100 personnel records. History starts when this feature is enabled.

## Scope and validation

V5 adds employee fields, department parents, organization settings, reference items, employment history, change requests and personnel records. V6 adds company constraints, grants and forced row security in shared mode. See [API](API.md).

Calendar settings, holidays and policies are stored for subsequent scheduling, leave and payroll work. Existing calculations retain their previous rules. Branding is limited to the display name. Contracts and confirmations are text records. Private file delivery, full banking data, XLSX, large-directory server filtering and full historical pagination remain open.

To repeat the browser test, start a fresh disposable demo on a separate port with its own empty database. From web run `WORKFORCE_TEST_URL=http://127.0.0.1:18085/ node workforce-check.mjs` with the matching port. It changes settings and creates test records. Never use a retained database.
