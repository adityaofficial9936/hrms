# ADR 001 · Shared PostgreSQL with scoped rows
Proposed for review before P02.

Separate deployments currently prevent shared memberships. A schema per organization multiplies migration work. Choose a shared schema, tenant keys on owned records, composite references, application filtering and forced row policies. Keep account membership lookup separate and minimal. This reduces provisioning work but concentrates operational risk. Block shared traffic until isolation tests pass under the actual runtime role. Revisit dedicated databases for contractual residency or measured load.
