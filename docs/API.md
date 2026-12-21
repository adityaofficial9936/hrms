# REST contract

## Existing pilot under /api/v1

|Method|Routes|Caller|
|---|---|---|
|GET|/session, /careers|Public CSRF bootstrap and openings|
|POST|/auth/login, /careers|Session login and application with CSRF|
|POST|/auth/logout, /password|Session termination and password change|
|GET|/workspace|Authenticated role-scoped snapshot|
|POST|/departments, /employees/{id}/deactivate|Admin|
|POST, PATCH|/employees, /employees/{id} respectively|Admin or HR with account restrictions|
|POST|/jobs, /jobs/{id}/close|Hiring roles|
|PATCH|/applications/{id}/status|Hiring roles|
|POST|/attendance/check-in, /attendance/check-out, /leaves|Own records|
|PATCH|/leaves/{id}/{decision}|Owner cancellation or eligible reviewer|
|POST|/payroll/generate|Admin or HR simulation|
|POST, PATCH|/reviews, /reviews/{id} respectively|Authorized reviewer|

## Proposed changes

Introduce GET /memberships and POST /sessions/switch with a server-verified membership. Issue a fresh scope and clear browser state on switch. Incrementally replace /workspace with DTOs such as GET /employees?limit=25&sort=name and GET /attendance/me. Use stable ID tie-breakers, opaque tenant-bound cursors and a maximum page size of 100. Return items and nextCursor. Mask private fields before serialization. Document changes with Springdoc and contract tests. Retain incompatible legacy routes only in the isolated pilot.

For POST /applications/{id}/convert and financial commands, require Idempotency-Key scoped to tenant, principal and operation. Store request digest and result atomically. Identical retry returns the authorized prior result, changed payload returns 409. Conditional edits require the expected version. Return 201 and Location on creation, 204 for empty success, 400 for validation, 401 for missing authentication, 403 for missing permission, 404 for invisible resources, 409 for state conflict, 429 for limits and 503 for unavailable dependencies.

Use RFC 9457 application/problem+json with type, title, status, sanitized detail, instance, requestId and safe field errors. Propagate request IDs through outbox and logs. Never return stack traces, raw SQL or foreign identifiers. Verify inbound webhook bytes before processing, deduplicate by provider account and event, and route from a trusted account mapping.
