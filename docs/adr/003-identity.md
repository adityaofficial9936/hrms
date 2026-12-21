# ADR 003 · Global account, scoped access
Proposed for review before P02.

A single employee row cannot represent a contractor at two organizations. Separate verified identity from membership, employee and candidate. Keep the existing session flow isolated during migration. Target short-lived audience-bound access JWTs in memory and rotated opaque refresh credentials in secure HttpOnly cookies. Protect cookie endpoints against CSRF. Persist refresh family state and reject replay, revoking the family. Recheck membership and session version on protected operations. This sacrifices fully stateless authorization for timely revocation. Revisit the browser token model with a security reviewer before switching authentication.
