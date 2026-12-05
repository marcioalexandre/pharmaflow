# Implementation status

Follow [the master implementation prompt](MASTER_IMPLEMENTATION_PROMPT.md) and [the roadmap](ROADMAP.md). Automated test execution is deferred until Phase 05; tests run before this policy was adopted are historical evidence only.

## Phase checklist

- [x] Phase 01 — Project initialization
- [x] Phase 02 — Domain, persistence & HTTP idempotency
- [x] Phase 03 — Transactional Outbox, Inbox & RabbitMQ
- [x] Phase 04 — Patient & staff interfaces
- [ ] Phase 05 — Integration & resilience testing
- [ ] Phase 06 — Documentation & final review

## Phase 01 — COMPLETED

- Objectives: initialize the backend, frontend, profiles, schema and local infrastructure.
- Completed: wrapper, Java 21 compilation, MapStruct, frontend build, Flyway migrations, seed inventory, Docker Compose and health checks.
- Files: `backend/`, `frontend/`, `compose.yaml`, `.env.example`, `.gitignore`, `README.md`.
- VERIFIED: `./gradlew compileKotlin compileJava`, `npm run build`, `docker compose up --build -d`, health checks and seeded inventory query in the preceding work.
- Historical: two Kotest smoke tests passed before the current deferment policy; they do not verify later code.
- Current automated test execution: DEFERRED TO PHASE 05.
- Limitations at completion: the application workflow and relay were not yet implemented. The test profile disables scheduled relay execution.

## Phase 02 — COMPLETED WITH LIMITATIONS

- Objectives: domain state machine, atomic inventory reservation and restoration, HTTP idempotency, use cases, persistence ports and atomic outbox writes.
- Completed: creation adapter, ordered inventory locking, persisted idempotency claim/result, initial outbox insertion, immutable DTOs, JPA mappings, domain transition rules, task-gated workflow actions, synchronous rejection stock restoration, catalog, task and tracking queries. Compilation and local startup/schema validation succeeded.
- Remaining: execute deferred correctness, concurrency, rollback and mapping tests in Phase 05. No correctness or concurrency verification is claimed.
- Files: `backend/src/main/kotlin/com/pharmacyflow/prescription/`, `README.md`.
- VERIFIED: `cd backend && ./gradlew compileKotlin compileJava --dry-run` showed no test tasks; `./gradlew compileKotlin compileJava` succeeded; after `./gradlew bootRun --dry-run` showed no test tasks, local-profile `bootRun` started and Hibernate validated the mapped schema. These checks do not prove transaction or concurrency correctness.
- Automated tests: DEFERRED TO PHASE 05. No claim is made that creation, concurrency, rollback or replay is verified.
- Architectural decision: PostgreSQL-specific SQL is isolated in the persistence adapter for key claim, ticket sequence and JSONB; ordinary prescription, item, task and history persistence uses JPA. Workflow actions are orchestrated by the application service through an application-owned transaction boundary; creation uses a transactional persistence decorator.
- Blockers: none identified.

## Phase 03 — COMPLETED WITH LIMITATIONS

- Objectives: durable RabbitMQ topology, outbox relay, transactional inbox, idempotent consumers, retry and dead-letter handling.
- Completed: durable exchange, work and dead-letter queues; scheduled outbox relay with correlated confirmations, mandatory returns and retry metadata; transactional inbox adapter and listener delegation; bounded listener retry configuration.
- Remaining: execute the full routing, acknowledgement, failure and recovery verification in Phase 05. Spring Boot 4 configuration metadata was inspected to select `max-retries`.
- Files: `backend/src/main/kotlin/com/pharmacyflow/messaging/`, `application.yml`, `README.md`. `cd backend && ./gradlew compileKotlin compileJava` succeeded; its task dependencies were inspected during Phase 02 and do not include tests. Local-profile `bootRun` started after the inbox refactor with the relay scheduler disabled. The retry property name was subsequently corrected using Spring Boot 4 configuration metadata; the backend compiled again.
- Automated tests: DEFERRED TO PHASE 05. Routing, confirm/return behavior, inbox atomicity, retry and recovery are not verified.
- Decision: one locked outbox event is published per bounded relay transaction; retry preserves the event ID. No exactly-once delivery is claimed.

## Phase 04 — COMPLETED WITH LIMITATIONS

- Objectives: complete REST/SSE, patient tracking and staff interfaces.
- Completed: REST endpoints for catalog, creation, staff tasks and transitions, private tracking and public called tickets; periodic authoritative SSE snapshots; React patient, staff and waiting-room views; same-origin proxy configuration.
- Remaining: execute REST, SSE, browser accessibility, patient isolation and complete workflow checks in Phase 05.
- Files: `backend/src/main/kotlin/com/pharmacyflow/prescription/adapter/inbound/web/`, `frontend/src/`, `frontend/nginx.conf`, frontend configuration.
- VERIFIED: `cd backend && ./gradlew compileKotlin compileJava`, `cd frontend && npm run build`, and `docker compose up --build -d` succeeded after the final implementation edits. Backend health reported UP and the frontend returned HTTP 200. `compileTestKotlin` was inspected with `--dry-run`, initially failed due to a test-source error, then succeeded after the error was corrected; no tests were executed in this phase. Automated tests: DEFERRED TO PHASE 05.
- Limitations: no claim yet that the complete journey, SSE, idempotency, privacy or recovery works end to end; no browser accessibility checks have been executed.

## Phase 05 — IN PROGRESS

- Objectives: implement and execute complete automated correctness, concurrency, messaging, SSE and end-to-end coverage; repair defects.
- Completed: the latest unfiltered full suite completed with 30 passing tests before the user's request to stop further test execution. Coverage includes real PostgreSQL and RabbitMQ, HTTP workflow, SSE reconnect/isolation, broker outage/recovery, confirmed-but-rolled-back publication, simulated publisher failures, concurrent idempotency and inbox deduplication, DLQ replay, and a deferred database commit-failure/replay case.
- Remaining: additional specified endpoint/service exception cases and full browser accessibility/security review remain incomplete; see `VERIFICATION.md`. This phase remains in progress because the requested test matrix is not complete.
- Files: `backend/src/test/kotlin/com/pharmacyflow/prescription/`, `docs/VERIFICATION.md`; the targeted `--tests` command failed during Kotest discovery while unfiltered suite discovery passed. `npm ci` and `npm run build` passed. Headless Chrome loaded the staff catalog and waiting room; this is not a full accessibility audit.
- Decisions and limitations: publisher negative-ack and timeout cases use simulated confirms. A real PostgreSQL deferred-constraint failure verified the listener's failed-commit rollback, DLQ routing and replay, but an actual process crash between commit and acknowledgement was not simulated. The latest test execution was already in flight before the user requested no further tests; no additional tests are being run.
- PDF use-case audit: its receive/reserve, approval routing, approval-to-packaging, packaging-to-delivery and patient-call/tracking journey is mapped in `docs/VERIFICATION.md`. Added an isolated Testcontainers-backed HTTP test that checks the exact called ticket and patient tracking through delivery; `compileTestKotlin` passed, but tests were not run. The user's latest run failed at tracking with 404; the controller was restored, and this fix awaits user rerun.

## Phase 06 — IN PROGRESS

- Objectives: final documentation, diagrams, demonstration guide and evidence-based review.
- Completed: master prompt, roadmap, README, demo guide, architecture diagrams, verification matrix and implementation status have been maintained.
- Remaining: final repository review and delivery report after the Phase 05 matrix is complete.
- Files: `README.md`, `docs/MASTER_IMPLEMENTATION_PROMPT.md`, `docs/ROADMAP.md`, `docs/ARCHITECTURE_DIAGRAMS.md`, `docs/DEMO.md`, `docs/VERIFICATION.md`.
- Decisions, deviations, limitations and blockers: Phase 06 documentation has been drafted ahead of completion; final review remains pending.

## Package structure update

- Controllers now contain endpoint declarations only. HTTP DTOs, MapStruct web mappers and exception advice are in dedicated `dto/`, `mapper/` and `advice/` folders.
- Application code is separated into models, exceptions, outbound ports and use cases; Spring bean wiring and RabbitMQ configuration are under `infrastructure/`; JPA entities are under `infrastructure/persistence/entity/`.
- Added the requested English Mermaid order-to-PostgreSQL adapter diagram to `docs/ARCHITECTURE_DIAGRAMS.md`.
- `cd backend && ./gradlew compileKotlin` completed successfully after this package reorganization. No tests were run for this change.
- Follow-up audit found and separated similar mixed-responsibility files: prescription workflow and creation use cases, their models and outbound ports; messaging handler, command and inbox port; domain state, value models and exceptions; and the persistence MapStruct interface. `./gradlew ktlintFormat`, `./gradlew ktlintCheck`, and `./gradlew compileKotlin` passed after the extraction. No tests were executed.
- Domain exceptions now have individual files under `prescription/domain/exception/`; the idempotency conflict is an application exception under `prescription/application/exception/`. `./gradlew ktlintFormat`, `./gradlew ktlintCheck`, and `./gradlew compileKotlin` passed after this change. Tests were not run.
- The MapStruct smoke contract now lives under `src/test/kotlin/com/pharmacyflow/infrastructure/mapping/`, with MapStruct kapt enabled for test sources. The main artifact no longer includes this sample.
- The user-run `WorkflowIntegrationTest` reported 404 for `GET /api/tracking/{token}` at its post-call assertion. The tracking snapshot controller was missing after the controller reorganization; it has been restored in its own file. Formatting and `compileKotlin` pass, but the workflow test has not been rerun and remains unverified.
