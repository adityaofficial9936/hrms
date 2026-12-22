# Documents and onboarding

Use synthetic files and test accounts until storage, malware detection, privacy and retention controls have been validated for your deployment. The local demo has no live antivirus service.

## Join a new employee

1. Complete the hiring process, then move an accepted candidate to Onboarding. HR and administrators can open **Onboarding → New template**. Choose the job's department, supply the exact agreement and policy text and define one HR task and one IT task. Name the evidence required when the plan needs a file.
2. Under **New hires**, select **Start plan**. Choose a matching template, active HR owner, IT owner and buddy. Record the equipment allocation, induction in India Standard Time and probation end. The two owners receive in-app notices. Each can finish only their own work under **My tasks**. IT is an assignment to an active employee. It grants no HR access.
3. A direct applicant returns to **Track application** with their private code, reads the agreement and policy, confirms acceptance and uploads requested evidence. Keep codes out of URLs, analytics and logs. A manual applicant has no portal. HR can record witnessed offline acceptance and submit evidence for that applicant. The acknowledgement is an application record. No electronic signature provider is connected.
4. In **Documents**, HR reviews scanned evidence and verifies its contents. The uploader and employee subject cannot approve their own files. A second HR officer is needed for staff uploads. After a scanner outage, use **Retry scan**. There is no manual override for quarantine.
5. In **New hires** reopen the plan once tasks, acceptance and required evidence are complete. Select the joining date and create the employee. Pilot users need an initial password. Shared hires are linked through the existing membership and activation system. The candidate code is revoked. Approved evidence and an acknowledgement receipt become employee records.
6. Check **Documents → My files** and the employee assignment. A scheduled check notifies the employee about approved document expiry and HR about an onboarded employee's probation end within 14 days. The worker records one notice per milestone.

## Document lifecycle

- Personal uploads belong to the signed-in employee. HR can also submit company policies, templates, contracts and letters. Text letters can use approved text templates with {{name}}, {{title}} and {{department}}. Generated text is stored as plain UTF-8, requires human review and cannot include binary attachments. A joining receipt is generated automatically from the accepted terms.
- File uploads accept PDF, DOCX and UTF-8 TXT up to 5 MiB. Validation checks the filename extension and content markers. DOCX processing bounds entry count and expanded bytes. Content checks cannot establish that a file is safe. A clean scanner result enables HR review only. Malware findings block access. Missing, invalid or inconclusive results retain quarantine.
- Authorized downloads stream through a fresh application permission check with attachment disposition and no-store caching. There is no reusable public link. HR can download a clean file for review. Other employees need approval and ownership or an approved policy. Expired or archived versions cannot be downloaded. Available metadata and history are capped at 200 documents and 100 events.
- A revision creates an immutable new payload with its own approval state. Earlier approved revisions remain available until expiry or archive. Retain-until dates block early archiving. Archive disables access without erasing bytes. Permanent deletion, retention schedules and legal holds require separate design and review. No data purge runs automatically.

## Deployment configuration

|Property|Behavior|
|---|---|
|peoplecore.clamd-port|Default 0 leaves all uploads quarantined. Set the port for an operator-managed ClamAV daemon on loopback with current signatures, INSTREAM support and adequate size limits. The service imposes an eight-second scan budget.|
|peoplecore.storage.bucket|Private S3-compatible bucket. Unconfigured storage uses database byte columns for local evaluation.|
|peoplecore.storage.region|Required with a bucket. Supply credentials through the AWS SDK default provider chain.|
|peoplecore.storage.endpoint|Optional HTTPS endpoint for a compatible service. Custom endpoints use path-style addressing.|

Use separate private storage per environment, encryption at rest, restrictive service credentials and blocked public access. Objects use company UUID and document UUID keys in shared mode. The single-company prefix is single. Use a separate bucket per single-company deployment. The SDK uses conditional writes. Verify that the chosen endpoint supports these operations. Reads check the expected key, byte limit and stored digest. S3 writes are outside database rollback. Reconcile orphan objects before any controlled cleanup. Restore the database and object versions together. Changing bucket configuration does not migrate existing content.

V13 adds private_documents, document_events, joining_templates, joining_plans and joining_tasks. V14 adds company keys, scoped references, forced row policies and restricted grants. The shared startup check now covers 31 tables. Back up the application, database and configured storage before upgrading. Keep the matching versions together for rollback.

## Verification and remaining work

The scanner protocol test uses a local socket fixture. The shared conversion test substitutes scan verdicts. Neither validates live malware detection. Run the scanner and object-storage integration checks against your approved staging services before enabling real files. No live bucket, scanner, identity verification or signature provider was used. HR and IT assignments are fixed once created. One requested evidence category per plan and ten attempts are supported. Changing a plan or replacing inactive owners needs further workflow support. Portal codes still expire after 90 days and have no recovery path.

From web, run `JOINING_TEST_URL=http://127.0.0.1:18088/ node joining-check.mjs` on a fresh disposable demo with scanning disabled. It writes test employee records. Never target a retained database.
