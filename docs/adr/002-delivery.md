# ADR 002 · Modular monolith and durable events
Proposed for review before P01.

Conversion and approval span multiple records requiring atomic commits. Choose one deployable with private feature packages over independently deployed business services. Write state, audit and outbox rows in one transaction. Workers lease due rows, use stable delivery keys, back off and quarantine exhausted jobs. Consumers deduplicate by tenant, event and handler. Provider timeouts with unknown outcomes require reconciliation before retry. This adds a polling delay and operational queues. Revisit service extraction only with measured ownership or scaling needs.
