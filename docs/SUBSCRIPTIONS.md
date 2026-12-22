# Phase 15 · Subscription sandbox

Use synthetic data only. Existing installations start unmanaged. Opening **Subscription** does not activate limits. The activation button starts a single trial that cannot be reset through the UI. No account on the existing demo needs activation to explore the page.

## Subscription and usage

1. As a company administrator, review seat and document usage. The sandbox uses illustrative USD prices for 30 days. Core costs 5 per active employee with a maximum of 100 seats and 500 document versions. Plus costs 9 with up to 1,000 seats and 5,000 versions. These are testing defaults. All active employee rows count, including administrators. Document capacity counts retained versions across categories, independent of file size.
2. Start a Plus trial only when evaluating enforcement. It includes the activation day and the next 13 company dates. Seven further dates provide grace. Starting on the following date, employee creation, imports of new records, candidate conversion to an employee and new analytics generation are blocked. Existing HR data remains accessible. Existing report access retains normal expiry. Document quotas apply while managed. Other HR workflows remain available.
3. Create an invoice for a tier that fits current usage. Only one can be open. Active seats, currency and unit price are captured. If the number of employees changes, void the invoice and create a replacement. Simulate payment with the exact amount and currency. An event UUID may be retried with its original actor and payload. Conflicting reuse is rejected. Success immediately changes the tier and adds 30 days after existing coverage or from today if it has lapsed. No proration, tax, discounts, bank processing or real payment provider is involved.
4. Daily analytics delivery requires Plus and its feature switch after activation. A disabled switch or expired grace pauses generation. Administrators can still cancel report schedules. Company administration requires subscription.manage in shared mode.

## Support

Administrators can invite a named active colleague for one to 60 minutes. Use the subject and purpose fields only for nonsensitive operational details. This is an internal support simulation. No outside support account or impersonation is created. The recipient can read two aggregate counts and record a resolution. The grant does not add access to employee rows, documents, invoices or payments. Existing independent role permissions still apply.

Each usage read checks recipient, grant, expiry and active administrator authority and records a support_reads event and audit entry. The issuing administrator sees the view count and can revoke early. Resolution ends access. Refresh to remove stale cards. Previously displayed information cannot be recalled. External support identity, independent audit review and real-time security alerts remain open.

## Shared operator controls

V33 creates five tenant business tables. V34 adds forced tenant policies, scoped references and uniqueness, restricted grants and an operator-only provisioning request registry. Startup checks 76 protected business tables. The application login cannot execute the operator functions.

After independent owner verification, a trusted database operator can use provision_once with a request UUID, company slug, display name, owner email and owner name. Retrying identical input returns the same company. Reusing the UUID with different details fails. The original provision_company remains available to operators. The new function is the preferred retry-safe entry point.

The operator function set_company_access takes a company UUID and enabled boolean. Suspension deactivates the company, revokes existing sessions and writes a security event. Reactivation requires a fresh login. This is independent of subscription grace. No company data is erased. Restore matching application and database backups together.

## Limits

The sandbox has no public registration, full platform administrator console, custom pricing editor, global messaging, custom domains, logo hosting, byte-based storage accounting, real gateway reconciliation, comprehensive account export or closure. Existing organization naming, readiness and analytics functions remain separate. Before production, isolate simulation actions from paid entitlements, review operator access, test resource contention and integrate a verified provider. The browser workflow creates staff, activates the trial and simulates payments. Run web/subscription-check.mjs only on a disposable demo with SUBSCRIPTION_TEST_URL set to http://127.0.0.1:18097/.
