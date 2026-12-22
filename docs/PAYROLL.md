# Payroll · Phase 9 local evaluation

Use only synthetic inputs. The monthly preview and the existing INR payslip generator are separate simulations. Neither can send payments, finalize payroll, publish statutory reports or produce bank files. A locked preview is a permanent local record. It does not approve pay or change the attendance cutoff.

## Evaluate a month

1. As HR or admin, open **Payroll → Salary structures**. Select an active employee, effective month and fixed inputs in the company currency. Use only currencies with two decimal places. The most recent applicable month and highest revision apply. A later revision preserves earlier rows.
2. Under **Adjustments**, choose the pay month and enter one-time amounts. Bonus, incentive and arrears increase gross. Reimbursement increases net separately. Loan, advance recovery and deduction reduce net. UnpaidHours is a quantity. Enter it manually after checking approved absences. Leave type labels never trigger pay changes.
3. Open **Monthly preview**. Select the same month and calculate. Only active staff with an applicable structure who joined by month end are included. A change without an eligible employee structure blocks the batch. Check the included roster before saving. Open Calculation details to inspect components and overtime.
4. Lock only a reviewed test case. The server recalculates and compares its snapshot fingerprint under the company lock. A stale result cannot be saved. Retry a transport failure with the same snapshot UUID and fingerprint. A different UUID cannot lock the same month twice. **History** reopens the original values independently of later name, attendance and salary edits.
5. For corrections, post a change in an open month. Reverse an amount once in the original or a later open month. Reversals retain their source reference. Unpaid hours can be reversed only in their original open month. Correct a locked unpaid-hours result with an independently calculated adjustment. Salary revisions affecting an already locked month are refused. The current guard also prevents backdating before the latest locked period for other employees.

## Simulation arithmetic

These assumptions are for evaluating the interface with synthetic amounts. None is an approved employment or tax rule.

- Basic, housing and other allowances form a monthly fixed amount. The eligible fraction counts calendar days from joining through month end inclusive. Fixed pay and each manually specified monthly contribution are prorated independently.
- Loss uses the monthly fixed amount times manually entered unpaid hours divided by eight times the calendar days in the month. A quantity above eligible days times eight fails. Closed attendance extra minutes are summed for the eligible range and multiplied by the specified hourly rate divided by 60. Open sessions contribute no overtime. Attendance need not be locked for this simulation.
- Monetary divisions use BigDecimal with two decimal places and HALF_UP rounding. Gross equals prorated fixed less unpaid loss plus overtime and variable earnings. Cost equals gross plus prorated employer contribution. Net equals gross plus reimbursement less employee contribution and other deductions. Negative net or an unreconciled batch fails.
- A reversal uses the opposite sign. The example suite covers calendar proration, loss, overtime rounding, arrears, reimbursement, loan recovery and employer cost. It provides software regression evidence only.

## Evidence and access

The rule register stores jurisdiction, employer scope, code, version, inclusive dates, source, example reference, percent, rounding and expected examples. It supports only testing a supplied basis times a supplied percentage, rounded once to two decimal places. All examples must replay exactly. Overlapping non-rejected versions are blocked. A coverage check requires independently checked versions for every date of the selected month in the same jurisdiction, scope and code. It rejects gaps and replays each matching version. The reference text is not proof of signature or reviewer qualification.

Salary structures and rule evidence support two independent input checks. An eligible HR or administrator records the first check. A different administrator performs the second. Authors and salary subjects cannot check their own input. Rejection closes the review. Rejected salary revisions cannot enter new previews. Unreviewed inputs may be simulated. Checks do not approve simulations. No statutory rule is applied to a salary. Live execution has no endpoint or enable switch.

V19 adds pay_rules, pay_terms, pay_changes, pay_checks and pay_previews. V20 applies tenant isolation, scoped references and select/insert-only privileges to those tables for the shared application role. Access requires HR or admin plus payroll.generate in shared mode. Audit messages record actions and references without input values. Snapshot views are staff-only. Employees retain their existing self-service simulated payslips.

## Release blockers

Obtain qualified independent approval of jurisdiction, employer applicability, source versions, precision, examples and reporting obligations. Implement and separately verify applicable formulas, signed evidence verification, payroll-specific reviewer grants, locked attendance and leave reconciliation, finalization, adjustments to settled pay, password-protected delivery if required, payment reconciliation, settlement and statutory exports. Verify retention, access logging, bulk performance and large-value formatting before processing real records. No employee tax proofs, bank details or government credentials are needed for this evaluation.
