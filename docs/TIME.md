# Attendance and schedules · Phase 7

Use Attendance in a synthetic company. The daily report, sessions, roster and calendar each cover 35 days from the selected date. Search filters the visible range and CSV includes all matching rows. Requests also show older pending items. Employees see their own time, managers their department and HR and administrators the company. Calendar dates and office labels are company-visible.

## Scheduling

1. Configure the company zone and working weekdays in Organization. Assign offices before allocation. Existing Organization holidays apply company-wide.
2. In Calendar, publish a holiday for everyone or one office. Annual entries repeat from the first event year, skipping nonexistent dates. Optional and restricted dates and events are informational. Only Holiday excludes a date by default. Published assignments remain unchanged when calendars change.
3. In Roster select up to 100 employees and up to 31 consecutive days. Earlier end times finish the next day. Select the off-day override for holiday coverage. One assignment per employee and start date is supported. Overlaps across dates fail the entire publication. Identical assignments can be retried. New start and end times require an employee shift change and independent approval. Revisions are retained.
4. A scheduled interval containing check-in determines the work date, otherwise the current company date applies. Repeated or missing wall times at clock transitions are rejected for scheduled boundaries. Session timestamps are instants. Durations reflect real elapsed time across midnight and clock changes.

## Recording and review

- Check in from Office or Remote. Pause and resume to record actual breaks. End the break before checkout. A second session can start after checkout. Offline writes are not queued. Refresh after a lost connection and submit missing sessions for review.
- Daily worked minutes sum closed intervals less recorded breaks, rounded down once. A planned break reduces the target only. Grace reduces reported arrival delay. Flexible shifts suppress delay and early departure. Extra minutes exceed the target. A complete target earns Full, at least half earns Half, otherwise Short. Unassigned days use 09:00 to 18:00, 30 minutes of grace and a planned 60-minute break. These provisional labels have no pay effect. Validate with each employer before release.
- Request a missing session, a missed checkout for an open session without breaks or a future shift change. Use the assignment zone. A manager in the same department or HR or admin may approve or reject someone else's pending request. The service rechecks eligibility, roster revision, overlap and cutoff before applying changes. No delegated or multi-stage approval. Requests are independent of the generic workflow inbox.
- Admin may permanently close through a completed local date. Pending requests and open days block closure, including legacy records. The cutoff uses work date. There is no reopen or payroll finalization operation. Resolve stale records before deactivating people. Existing daily records remain in IST without synthetic session history. Owners can close legacy open days, but cannot add sessions to those dates.

## Operations and limits

V15 extends daily attendance and creates calendar_dates, roster, clock_sessions, time_changes and time_cutoffs. V16 forces tenant policies and composite references and introduces time.decide. Shared roster and calendar writers need people.write. A tenant department lock serializes writes with schedule changes and cutoffs. The database independently enforces one open session per employee. Audit messages exclude request reasons. Load testing, server pagination, correction of completed sessions and stale legacy record reconciliation remain open.

Optional peoplecore.office-networks accepts comma-separated direct client IPs or CIDRs for the deployment. Empty permits all. Office mode checks the servlet peer address. Remote mode is self-declared. Do not depend on this behind a reverse proxy or as proof of physical presence. Network deployment verification, Wi-Fi, location consent and geofencing, QR and biometrics are outstanding. No GPS or biometric data is collected.

Remaining work includes automatic rotations, split shifts, swaps, reminders, configurable credit thresholds, regional rule sets, optional holiday allowances, birthday and anniversary privacy settings, combined interview and availability views, calendar sync and offline device ingestion. [Leave](LEAVE.md) now uses roster and holiday dates. Payroll remains unchanged. Use only synthetic data.
