# Design review questions

|Question|Evidence or design tradeoff|
|---|---|
|What prevents duplicate attendance today?|V1 has a composite employee/day key. Multiple sessions will need a scoped open-session constraint and a work-date policy.|
|What happens if a hire fails midway?|Workspace.create participates in a transaction. PeopleCoreTest.hire checks rollback. Joining locks the application before insertion. A matching retry returns success without creating a second account. An external object write is outside the database transaction and requires orphan reconciliation.|
|Why is role checking insufficient?|A dual member can be HR in one company and an employee in another. Authorization needs a verified active membership and resource scope.|
|How can pooled connections leak scope?|Session-level settings can survive reuse. Test transaction-local context after rollback using a one-connection pool.|
|Why use decimal arithmetic?|Compensation.Pay uses BigDecimal. A production calculation also needs approved rounding and effective policy versions.|
|How does a timeout differ from a rejected payment?|A timeout leaves the outcome unknown. Reconcile by stable provider reference before resubmitting.|
|Why split workspace reads?|An aggregate snapshot fetches unnecessary rows and fields. Scoped projections allow bounded queries and narrower permissions.|
