# Phase 11 · Expenses, project time and assets

Use synthetic data. The three pages appear under Operations. HR and administrators maintain setup and see company records. Employees see their own activity and current equipment. Active managers can review another employee in their department when the employee reports to them or has no recorded manager. HR can review across departments. A user cannot review their own claim or time.

## Expenses

1. Add a category under **Categories**. The company currency is captured at creation. Set a positive per-claim ceiling and optionally a rate per kilometre. For example, a travel category accepts an amount and a mileage category accepts distance. Mileage rounds half up to two decimals.
2. Submit an expense date, purpose, cost center, and either an amount or distance. An optional project requires membership. To attach evidence, first upload a Personal file in Documents. Select an approved, unexpired version owned by the claimant. The normal document download authorization and expiry checks still apply. Managers have no new document access. A live scanning provider remains unverified.
3. Manager or HR completes the first review. A separate administrator handles finance review. The amount can only decrease. Zero rejects. The claimant cannot record their own payment. This administrator mapping is for evaluation and requires a production decision on finance access.
4. Record each external payment with a unique reference. The application sends no funds. Partial payments cannot exceed the balance. The same UUID and payload can be retried safely. Duplicate claim matching uses employee, date, category, amount and trimmed purpose. A linked receipt version cannot be reused. This does not detect similar text or different files containing the same invoice.
5. Optionally choose a payroll preview month when recording a payment. The transaction also creates a reimbursement adjustment under the existing payroll permissions, currency and period checks. An invalid preview rolls back both records. This requires an eligible salary structure before calculating the month. Reversing a simulated adjustment leaves the original external payment record intact. Do not manually add the same amount in Payroll.
6. Summary shows requested, approved and paid amounts by category and currency for visible claims.

## Project time

Create a client name, project and hourly cost. Assign staff and add tasks. Only assigned employees can log time. Use one entry per date, task and billing type. All entries together must fit within 1,440 minutes a day. Select a date to see its Monday-based week. Submit drafts individually. A manager or HR can return an entry with feedback. Correct the minutes and description before resubmitting. Approved entries are locked.

Reports group approved work by project and employee. Billable share divides billable minutes by approved minutes. Staff cost uses the project hourly rate multiplied by entry minutes divided by 60, rounded half up to two decimals per entry. These figures describe declared time. They do not measure employee performance. Client editing, task reassignment, deleting or moving drafts, weekly batch submission, invoice generation and project time posting to payroll remain open.

## Assets

Register a unique tag, category, model, condition and optional warranty date. HR or admin assigns available equipment. The sole current custodian can acknowledge it or report loss or damage. Transfers replace the custodian and clear acknowledgement. Return releases the holder. Lost or damaged items retain their custodian until staff recover them or take damaged equipment for maintenance. Restore releases an item back to inventory. Each action requires the current revision and appends an event visible to staff. Employee access ends on release. Exit clearance belongs to Phase 13.

## Controls and remaining work

Shared mode checks people.write for setup, operations.review for review, expenses.finance for administrator finance actions and payroll.generate for preview changes. Tenant policies and composite foreign keys cover all ten new tables. Writes take the company lock. Payment and asset events have no runtime update or delete grants. Audit and inbox messages omit claim values, descriptions and condition notes.

Review queues are module-specific. Generic approval routing, policy versioning, currencies with other decimal precision, payment corrections, validated cost-center references, bulk processing, pagination and production load testing remain open. Use the matching application and database backup together for rollback.

Run web/operations-check.mjs with OPERATIONS_TEST_URL set to http://127.0.0.1:18093/ on a fresh, isolated demo only. It creates accounts and business records.
