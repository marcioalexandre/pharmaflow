# Product requirements

## Source and assumptions
Challenge: Pharmacy Ordering System for a Product Engineer. Required technologies: Kotlin and RabbitMQ. Estimated effort: 2–5 hours. Prioritize a synchronous-feeling patient experience, with staff interfaces secondary. Cover inventory verification, pharmacist approval, packaging, pharmacist call and delivery. Document design and technology decisions.

Assumptions: single pharmacy; demo inventory measured in dispensing units; staff transcribe prescriptions; no medical decision automation, identity integration, payments or production authentication. All UI is English. No real patient data. Each order has a unique human-readable ticket and random private tracking token.

See `../INTENT.md` for product priorities and `SPEC.md` for detailed observable behavior and acceptance scenarios.

## Functional requirements
| ID | Requirement / acceptance criterion |
|---|---|
| R1 | Staff creates a prescription with one or more known medications and positive integer quantities. Duplicate medication lines are rejected. Invalid input returns 400. |
| R2 | Reserve all required quantities atomically, or none. Insufficient stock creates OUT_OF_STOCK with no approval task and a clear patient message. Concurrent requests never oversell. |
| R3 | Successful reservation creates PENDING_APPROVAL and an outbox event. RabbitMQ consumer creates one open approval task. Pharmacist can approve or reject only an open approval task. |
| R4 | Approval creates APPROVED and outbox event; RabbitMQ consumer creates packaging task. Packager starts and completes preparation, transitioning PACKAGING then READY_FOR_PICKUP. |
| R5 | Packaged event creates delivery task. Pharmacist calls ticket (CALLED), then confirms physical handover (DELIVERED). Invalid or repeated actions cannot repeat side effects. |
| R6 | Rejection changes status to REJECTED and restores all reserved quantities atomically, exactly once at business level. A rejected order cannot progress. |
| R7 | Patient opens private tracking link, sees ticket, current step, useful plain-language next action and live updates without refreshing. Reconnect recovers current committed state. No fabricated ETA. |
| R8 | Public waiting-room display shows only currently called ticket numbers, never patient identity, token or medication details. Staff can share tracking link; QR is optional. |
| R9 | RabbitMQ outage does not lose committed workflow events; relay retries. Duplicate deliveries do not create duplicate tasks or inventory changes. |
| R11 | Creation requires an Idempotency-Key UUID. Identical retries return the original status and body; same key with changed valid payload returns 409. Concurrent duplicate requests create only one prescription, stock reservation and outbox event. Failed transactions allow retry. Missing/malformed key returns 400. |
| R10 | Fresh clone runs using Docker Compose; README explains demo flow, architecture, trade-offs, tests and limitations. |

## Architectural and interface requirements
- Expose REST endpoints over HTTP with immutable JSON DTOs; retain SSE for live tracking.
- Use Kotlin on Java 21 (JDK 21 LTS) for backend compilation, testing and runtime. Use a single deployable Spring Boot 4 modular monolith, organized by business capability; no backend microservices.
- Use hexagonal architecture within a modular monolith. Keep domain models independent of infrastructure and separate from controller DTOs and persistence entities.
- Isolate JPA/Hibernate and database-specific SQL behind persistence adapters. Prefer standard JPA/JPQL and ANSI/ISO SQL when practical; preserve transactional correctness with documented PostgreSQL-specific exceptions.
- Acceptance: domain/use-case tests run without infrastructure; REST adapters invoke use cases; no ORM entities or framework types leak into domain/application contracts; existing real-database concurrency and messaging tests still pass. PostgreSQL is the only supported MVP database.

## Patient UX
Mobile-first, readable, accessible, clear progress timeline. RECEIVED/PENDING_APPROVAL = received/review; APPROVED/PACKAGING = preparing; READY_FOR_PICKUP = ready, wait for call; CALLED = proceed to counter; DELIVERED = collected. REJECTED/OUT_OF_STOCK = speak to pharmacist. Clearly distinguish disconnected/reconnecting from live. Never display misleading completion percentages or waiting estimates. Use text as well as color, keyboard navigation and aria-live for changes.

## Seed data (assumed quantities)
Amoxicillin 100; Ibuprofen 200; Lisinopril 80; Metformin 150; Atorvastatin 100.

## Test acceptance
Verify concurrent duplicate HTTP submissions, replay after restart, changed payload conflict, rollback and retry, and concurrent duplicate broker deliveries.
All backend tests must be written with Kotest, not JUnit Jupiter. Run the required PostgreSQL and RabbitMQ integration scenarios using Testcontainers, and report actual test results.

## Release priorities
Mandatory: full lifecycle, inventory safety, outbox, real broker routing, patient tracking, simple staff workflow and tests. Optional: QR code, polished animation. Out of scope: SMS, payments, production auth, multi-pharmacy, stock replenishment, real prescription validation, Redis and application-level caching.

## Mandatory technology acceptance constraints

- Kotlin/JVM on Java 21 LTS; Spring Boot 4.x stable; Gradle Kotlin DSL and Wrapper.
- Immutable Kotlin data class request/response DTOs; separate domain models and regular JPA entities.
- MapStruct compile-time mapping at adapter boundaries, with explicit domain factory calls where needed.
- Hibernate ORM as JPA provider, PostgreSQL JDBC driver, Flyway migrations as schema authority; Hibernate schema validation only.
- One modular-monolith backend deployment, organized by business feature, to minimize operational and implementation complexity within the timebox.
- Verify compilation and Flyway/Hibernate validation during implementation; execute Kotest discovery, DTO JSON round-trip and generated mapper tests in Phase 05.

## Environment acceptance criteria (V8)
- Local Compose starts backend, frontend, PostgreSQL and RabbitMQ with health checks and demo medication inventory.
- Automated integration tests start isolated real PostgreSQL/RabbitMQ containers and run Flyway schema migrations; fixtures are controlled by tests. No H2.
- Production configuration externalizes credentials, has no demo data by default, and uses the same application artifact; no production deployment is required.
- Document `docker compose up --build` and `cd backend && ./gradlew test` (Windows: `gradlew.bat test`). Report actual command results and any prerequisites or failures.
