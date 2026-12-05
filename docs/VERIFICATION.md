# Verification matrix

This is a live Phase 05 record. A passing scenario does not prove all related failure modes.

## Use cases from `Java_Kotlin_ Tech Challenge.pdf`

| Challenge use case | Integration-test coverage |
|---|---|
| Receive an order and verify/reserve inventory | `PrescriptionPersistenceTest` covers atomic reservation, insufficient stock, concurrency and rollback; the HTTP-to-broker workflow also creates through REST. |
| Route a valid order to the pharmacist approval queue | `PrescriptionPersistenceTest` verifies real RabbitMQ routing and task creation; `WorkflowIntegrationTest` observes the approval task through HTTP. |
| Pharmacist approval routes the order to packaging | `WorkflowIntegrationTest` approves through HTTP and observes the real-broker packaging task. |
| Packaging starts and completes fulfillment, then routes delivery | `WorkflowIntegrationTest` exercises both staff actions through HTTP and observes the real-broker delivery task. |
| Pharmacist calls the patient's ticket; patient tracks through delivery | The end-to-end test covers tracking/SSE; a focused Testcontainers test now asserts the exact ticket appears only while CALLED and that the private tracking view advances to DELIVERED. |

The focused patient-ticket test was added after the latest user-run suite and has **not been executed**. The latest reported suite failed earlier at `GET /api/tracking/{token}` with 404; the missing controller has since been restored. Rerun the suite to verify the current source.

| Scenario | Check | Actual result | Status |
|---|---|---|---|
| Java 21 backend compilation and schema validation | Gradle compilation and local-profile startup | Compiled; Flyway and Hibernate validated the local schema | VERIFIED |
| Frontend build | `npm ci`; `npm run build` | Dependency installation and production build succeeded | VERIFIED |
| Compose startup | `docker compose up --build -d` and health checks | Services started; frontend health initially failed on IPv6 `localhost`. Probe changed to IPv4 and services became healthy | VERIFIED |
| Domain state and request validation | `PrescriptionDomainTest` | State sequence, terminal rejection, canonical ordering and invalid lines passed | VERIFIED |
| Multi-item insufficient stock | PostgreSQL Testcontainers | No partial reservation or outbox event | VERIFIED |
| Competing stock and duplicate HTTP-operation keys | PostgreSQL Testcontainers service tests | Competing reservations did not oversell; concurrent identical-key calls reserved once | VERIFIED |
| Idempotency replay and conflict | PostgreSQL service and full HTTP workflow tests | Original result replayed; changed request conflicted | VERIFIED |
| Key rollback and retry | PostgreSQL Testcontainers | Unknown medication rolled back the key; retry succeeded | VERIFIED |
| Rejection and repeat | PostgreSQL Testcontainers | Inventory restored once; repeated rejection conflicted | VERIFIED |
| Outbox routing and mandatory return | PostgreSQL/RabbitMQ Testcontainers | Routable event delivered; unroutable event remained pending and recorded an attempt | VERIFIED |
| Broker outage and recovery | RabbitMQ Testcontainers | Broker application stopped and restarted; committed event stayed pending, then published | VERIFIED |
| Confirm-before-database-commit failure | PostgreSQL/RabbitMQ Testcontainers | Simulated transaction rollback after confirmation caused duplicate publication; inbox yielded one task | VERIFIED |
| Inbox duplication and rollback | PostgreSQL Testcontainers | Sequential and concurrent handler calls created one task; failure rolled back inbox claim | VERIFIED |
| Full HTTP and RabbitMQ workflow | User-run `WorkflowIntegrationTest` | Latest run failed at the patient tracking snapshot request (`GET /api/tracking/{token}` returned 404); a missing controller has since been restored, pending rerun | FAILED |
| SSE and reconnection | `WorkflowIntegrationTest` | Not reached in the latest run after the tracking endpoint failure; prior result predates the controller reorganization | NOT EXECUTED |
| Publisher negative acknowledgement and timeout | PostgreSQL with simulated publisher confirms | Both simulated failures left events pending and recorded attempts | VERIFIED |
| Listener failure, DLQ and replay | RabbitMQ Testcontainers and real listeners | A failed consumer rolled back its inbox claim, reached the DLQ and succeeded on replay | VERIFIED |
| Listener database commit failure, DLQ and replay | Real RabbitMQ listener plus PostgreSQL deferred constraint trigger | Commit failure rolled back inbox and task, listener delivery retried to DLQ, then replay succeeded after removing the injected failure | VERIFIED |
| Listener ACK timing under process crash after commit | Not executed | Commit-failure rollback is tested; process termination in the commit-to-ACK window is not | NOT EXECUTED |
| Creation idempotency after application restart | PostgreSQL Testcontainers with application context restart | Original application result and stock state persisted; pending event published after restart. HTTP replay was checked separately without a restart | VERIFIED |
| Forced rollback after stock/outbox writes | PostgreSQL Testcontainers with transaction failure injection | Prescription, stock change, outbox event and key rolled back; retry succeeded | VERIFIED |
| Concurrent conflicting keys and reversed multi-item lock order | PostgreSQL Testcontainers | One conflicting-key winner; competing multi-item requests completed without oversell | VERIFIED |
| Browser smoke check | Headless Chrome against Compose | Staff page loaded seeded catalog; waiting-room page rendered | VERIFIED |
| Full browser interaction and accessibility audit | Not yet executed | Basic labels and live-region markup observed; keyboard, contrast and assistive-technology behavior not audited | NOT EXECUTED |
| SSE rollback and cross-patient isolation | HTTP/SSE integration test | Rolled-back state and another patient’s update did not appear on the stream; reconnect returned committed state | VERIFIED |
| Malformed request and unavailable workflow actions | HTTP integration assertions | Invalid JSON, unsupported task type, unknown tracking token, and early/repeated workflow actions returned user-safe errors | VERIFIED |
| Production profile, secrets and deployment review | Not yet executed | Local demo is unauthenticated and is not production-ready | NOT EXECUTED |

A Gradle `--tests '*PrescriptionPersistenceTest'` run failed during Kotest 6.0.5 discovery (`Could not find spec TestDescriptor`); unfiltered full-suite runs discover the specs successfully. An earlier suite run failed because a test expected `IllegalStateException` instead of Spring's translated `InvalidDataAccessApiUsageException`; the expectation was corrected without removing the rollback assertion. See `IMPLEMENTATION_STATUS.md` for current test counts and phase status.
