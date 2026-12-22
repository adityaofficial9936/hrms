# Integration evaluation

In Management → Integrations, administrators can inspect the receiver, manage status keys and review delivery history. Delivery is disabled by default. This evaluation has no external providers or AI processing.

## Status access

Issue a named key for 1–90 days. Transfer the secret directly to the intended local client and dismiss it. Only the digest persists. Replace a lost key and revoke the old one. Each company can have 20 active keys. The status endpoint checks the issuer's continuing administrator access and company scope. Keep credentials out of URLs, logs and browser storage. A status key cannot queue events or access HR records.

## Optional local receiver

For isolated tests only, supply PEOPLECORE_PROBE_PORT (1024–65535) and PEOPLECORE_PROBE_SECRET (standard Base64 encoding of at least 32 random bytes) to the application and configure the trusted receiver with the same secret. Restart to apply changes. One deployment shares this signing secret. Drain pending events before rotating it. The fixed HTTP destination is `127.0.0.1:<port>/peoplecore/probe` with no redirects or proxies. Never point it at an unrelated local service.

Each request carries X-Company, X-Time (Unix seconds), Idempotency-Key (UUID) and X-Signature. The JSON contains only id and type (connection.test). Verify the lowercase hexadecimal HMAC-SHA256 of the following UTF-8 bytes, with LF separators and no trailing LF.

```text
v1
probe
<company>
<time>
<exact JSON body>
```

Check freshness and signature before accepting an event. Persist a unique company and event ID pair before returning 2xx. Send a signed POST to /api/v1/integrations/receipt with X-Company, X-Time, X-Probe (UUID) and X-Signature. Use the same format with receipt replacing probe and the UUID replacing the JSON. The allowed clock difference is 300 seconds. Duplicate successful acknowledgments have one effect.

## Delivery review

The worker commits Sending before transmission. Connection failures retry after 30 and 60 seconds before failure. An accepted event waits up to five minutes for a receipt. Ambiguous errors, HTTP rejection and stale sends enter Reconcile. Compare the UUID against receiver records and record the verified result. Do not assume a timeout means non-delivery. Cancel only queued or retrying events.

## Local assistance

Recruitment → Drafts creates editable job and interview templates in the browser. Reports summarizes visible snapshot metrics. Neither function publishes changes, calls a model or makes an employment decision.

## Verification and limits

Run web/integration-check.mjs with INTEGRATION_TEST_URL set to http://127.0.0.1:18098/ on a fresh disposable demo only. It creates and revokes a key. ProbeTest uses an ephemeral local receiver. SharedTest covers tenant boundaries. Production requires independent review, key management and provider-specific authorization, delivery and capacity testing. No live calendar, messaging, identity, biometric, accounting or payment adapters are enabled.
