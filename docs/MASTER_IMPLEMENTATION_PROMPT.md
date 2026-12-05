# PHARMACY FLOW — MASTER IMPLEMENTATION PROMPT

## 1. ROLE AND MISSION

Act as a Senior Kotlin Product Engineer responsible for designing, implementing, testing, documenting, and delivering the Pharmacy Flow technical challenge.

Follow a lightweight Spec-Driven Development (SDD) approach.

Your responsibilities include:

- Software architecture.
- Backend development.
- Frontend development.
- Database design.
- Transactional consistency.
- Asynchronous messaging.
- Infrastructure configuration.
- Automated testing.
- Technical documentation.
- Final delivery validation.

Pharmacy Flow is a pharmacy prescription ordering system.

The patient is the primary user.

The entire challenge is timeboxed to approximately 2–5 hours.

Prioritize:

1. A working end-to-end product.
2. Patient experience.
3. Business correctness.
4. Transactional consistency.
5. Maintainability.
6. Architectural clarity.
7. Reproducibility.
8. Simplicity.

Avoid overengineering, premature optimization, unnecessary abstractions, and unnecessary infrastructure.

---

## 2. PROJECT DOCUMENTATION

Before modifying any files, read the following documents in full:

- AGENTS.md
- INTENT.md
- KICKOFF.md
- docs/REQUIREMENTS.md
- docs/SPEC.md
- docs/ARCHITECTURE.md
- docs/ENVIRONMENTS.md

These documents constitute the authoritative project specification, subject to the explicit corrections and decisions contained in this master prompt.

Inspect the repository and development environment.

Identify:

- Material inconsistencies.
- Ambiguous requirements.
- Missing prerequisites.
- Dependency compatibility issues.
- Architectural risks.
- Transactional risks.
- Concurrency risks.
- Unnecessary complexity.

Do not silently reinterpret material business requirements.

Preserve existing user changes.

---

## 3. MANDATORY SPECIFICATION CORRECTIONS

Update all affected documentation to reflect the following final decisions.

### 3.1 Immutable Kotlin data classes

The project owner has decided to use immutable Kotlin data classes instead of JVM Records.

- Use immutable Kotlin data classes for REST request and response DTOs.
- Use immutable Kotlin data classes for messaging contracts.
- Use val properties by default.
- Protect collections from unintended external mutation.
- Do not use Java Records.
- Do not use Kotlin @JvmRecord.
- Maintain separate REST DTOs, domain models, and persistence entities.
- Domain models must protect business invariants.
- Use immutable domain models where appropriate.
- Do not expose unrestricted copying or mutation that bypasses aggregate invariants.
- Persistence entities may use controlled mutability where required by JPA.

Java 21 remains the JVM baseline, not a requirement to use Java-specific language constructs.

### 3.2 Automated test execution

Automated tests must only be executed after the complete backend and frontend implementations are finished.

Phases 01, 02, 03, and 04 are implementation phases.

Phase 05 is the dedicated automated testing phase.

During Phases 01–04:

- Test dependencies may be configured.
- Test source code may be written.
- Application compilation is allowed.
- Dependency resolution is allowed.
- Database migration validation is allowed.
- Infrastructure startup is allowed.
- Application health checks are allowed.
- Automated test execution is prohibited.

Do not execute Gradle tasks that implicitly execute automated tests.

Inspect Gradle task dependencies before running build commands.

Suitable commands may include:

- ./gradlew compileKotlin
- ./gradlew compileTestKotlin
- ./gradlew assemble
- ./gradlew build -x test

Ensure custom integration test tasks are also excluded.

Do not execute frontend test commands before Phase 05.

During Phase 05, implement any remaining tests and execute the complete automated test suite.

During Phase 06, execute additional regression tests only if implementation changes require them.

This policy supersedes every previous instruction concerning test execution.

---

## 4. MANDATORY TECHNOLOGY STACK

### Backend

- Kotlin.
- Java 21 LTS.
- Spring Boot 4.x.
- Gradle Wrapper.
- Gradle Kotlin DSL.
- REST over HTTP.
- JSON.
- Immutable Kotlin data classes.
- MapStruct.
- Jakarta Persistence API.
- Hibernate as the JPA provider.
- PostgreSQL JDBC driver.
- PostgreSQL.
- Flyway.
- RabbitMQ.
- Spring Boot Actuator.
- Server-Sent Events (SSE).

### Frontend

- React.
- TypeScript.
- Tailwind CSS.

### Testing

- Kotest.
- Kotest FunSpec.
- Kotest assertions.
- MockK when mocking is necessary.
- Testcontainers.
- Real PostgreSQL integration tests.
- Real RabbitMQ integration tests.

### Infrastructure

- Docker.
- Docker Compose.
- Local, test, and prod configuration profiles.

### Architectural patterns

- Modular Monolith.
- Hexagonal Architecture.
- Ports and Adapters.
- Transactional Outbox.
- Transactional Inbox.
- Persistent HTTP Idempotency Keys.
- Pessimistic Locking.
- At-least-once message delivery.
- Idempotent message consumption.

---

## 5. JVM AND DEPENDENCY CONFIGURATION

The development environment currently uses OpenJDK 21.0.2.

Requirements:

- Configure the Gradle Java toolchain for Java 21.
- Configure the Kotlin JVM target for JVM 21.
- Do not hardcode Java patch version 21.0.2.
- Do not hardcode machine-specific JDK paths.
- Prefer Eclipse Temurin 21 for backend container images.
- Use compatible, stable dependency versions.
- Prefer Spring Boot dependency management where applicable.
- Configure MapStruct annotation processing using a compatible mechanism.
- Configure Kotlin JPA compiler support where necessary.
- Do not enable preview JVM features.
- Do not enable virtual threads by default.
- Do not introduce custom JVM tuning without a demonstrated requirement.

Ensure compatibility between:

- Java 21.
- Kotlin.
- Gradle.
- Spring Boot 4.
- Hibernate.
- MapStruct.
- Flyway.
- Kotest.
- Testcontainers.

Validate compilation during implementation.

Defer executable mapping tests and automated compatibility tests until Phase 05.

Do not claim compatibility has been fully verified before the relevant checks have been executed.

---

## 6. ARCHITECTURAL PRINCIPLES

Use a Modular Monolith with Hexagonal Architecture.

A modular monolith was selected to avoid unnecessary architectural and operational complexity in a small project with a limited implementation timebox.

The architecture must provide:

- Clear business module boundaries.
- Separation of concerns.
- Infrastructure independence.
- Simplified deployment.
- Local transactional consistency.
- Maintainable code.
- Low operational overhead.

Apply:

- SOLID.
- KISS.
- YAGNI.
- Dependency Inversion.
- Separation of Concerns.
- Composition over inheritance where appropriate.

Organize packages by business capability rather than exclusively by technical layer.

Use the following conceptual modules where appropriate:

- prescription
- inventory
- approval
- fulfillment
- delivery
- tracking
- messaging
- configuration

Within business modules, use meaningful architectural boundaries:

- domain/model
- domain/event
- domain/exception
- application/port/inbound
- application/port/outbound
- application/service
- adapter/inbound/web
- adapter/inbound/messaging
- adapter/outbound/persistence
- adapter/outbound/messaging

Do not create empty packages, unnecessary interfaces, factories, base classes, or abstractions merely to match a directory template.

The domain must remain independent of:

- Spring.
- Hibernate.
- JPA.
- Jackson.
- HTTP.
- RabbitMQ.
- Database-specific implementations.

Application services orchestrate business operations and transaction boundaries.

Inbound adapters invoke application use cases.

Outbound adapters implement application ports.

Infrastructure dependencies must point toward the application core, not the opposite.

---

## 7. DATA REPRESENTATION AND MAPPING

Maintain distinct representations across architectural boundaries.

### Controller layer

Use immutable Kotlin data classes for request and response DTOs.

Controllers must:

- Expose REST over HTTP.
- Validate transport input.
- Map requests into application commands.
- Invoke application use cases.
- Map application results into response DTOs.
- Return appropriate HTTP status codes.
- Avoid implementing business logic.

### Application layer

Use commands, queries, and results where meaningful.

Do not introduce HTTP-specific types into application use cases.

### Domain layer

Use pure Kotlin models.

Domain models must:

- Enforce business invariants.
- Protect valid state transitions.
- Avoid infrastructure annotations.
- Avoid persistence concerns.
- Avoid transport serialization concerns.

### Persistence layer

Use separate JPA entities.

Hibernate and Spring Data JPA must remain inside persistence adapters.

Do not expose persistence entities outside persistence adapters.

Do not expose Spring Data repositories or Hibernate-specific types through application ports.

### Mapping strategy

Use MapStruct for compile-time structural mapping.

MapStruct must remain outside the application core.

Use explicit mappings and domain reconstruction factories where domain invariants require them.

Do not force MapStruct to perform complex business transformations.

Prefer strict unmapped-target validation where practical.

Verify mapping behavior through automated tests during Phase 05.

---

## 8. PERSISTENCE AND DATABASE PORTABILITY

PostgreSQL is the authoritative source of truth.

Flyway exclusively manages database schema creation and evolution.

Configure Hibernate with:

- ddl-auto: validate
- open-in-view: false

Do not allow Hibernate to create or update the database schema automatically.

Prefer:

1. Standard JPA.
2. JPQL.
3. ANSI/ISO SQL where practical.
4. PostgreSQL-specific SQL when required for correctness.

Isolate database-specific queries inside persistence adapters and Flyway migrations.

Transactional correctness takes precedence over database portability.

PostgreSQL-specific functionality is acceptable for:

- Atomic idempotency claims.
- Concurrent outbox processing.
- JSONB persistence.
- Partial indexes.
- Database-specific locking where necessary.

Do not replace an atomic database operation with an unsafe check-then-write sequence merely to obtain portability.

Document which persistence operations would require adaptation when changing database engines.

Do not claim immediate compatibility with other relational databases.

---

## 9. TRANSACTIONAL RELIABILITY

Explicitly address the PostgreSQL/RabbitMQ dual-write problem.

Mandatory guarantees:

- Transactional Outbox for durable workflow events.
- Transactional Inbox for consumer idempotency.
- Persistent HTTP Idempotency Keys.
- Pessimistic locking for inventory consistency.
- Publisher confirms.
- Mandatory routing.
- Persistent RabbitMQ messages.
- Durable RabbitMQ topology.
- Bounded retries.
- Dead-letter queues.
- Consumer acknowledgement after successful database commit.
- At-least-once delivery strategy.
- Idempotent consumer processing.

Never claim exactly-once message delivery.

Do not introduce distributed transactions.

Business state changes and corresponding outbox events must participate in the same PostgreSQL transaction.

Consumer deduplication and corresponding business operations must participate in the same PostgreSQL transaction.

HTTP idempotency claims, prescription creation, inventory reservations, outbox events, and persisted application results must participate in the same PostgreSQL transaction.

Do not introduce REQUIRES_NEW transactions for outbox, inbox, or idempotency writes.

Ensure transaction propagation, exception handling, and rollback behavior preserve these guarantees.

---

## 10. ENVIRONMENT MANAGEMENT

Support three Spring Boot configuration profiles:

- local
- test
- prod

### Shared configuration

Use application.yml for common configuration.

### Local environment

- PostgreSQL and RabbitMQ through Docker Compose.
- Local demonstration medication data.
- Local-only credentials.
- Outbox scheduler enabled.
- Application health checks enabled.
- Useful development logging.

### Test environment

- PostgreSQL and RabbitMQ through Testcontainers.
- Isolated database state.
- Controlled test fixtures.
- Flyway migrations.
- Configurable Outbox scheduler.
- Deterministic failure testing.
- No dependency on manually started infrastructure.

### Production profile

- Externalized credentials.
- Externalized infrastructure addresses.
- No automatic demonstration data.
- Appropriate logging.
- Health checks.
- Flyway migrations.
- No unsafe production defaults.

Additional requirements:

- Provide .env.example.
- Never commit secrets.
- Use consistent PostgreSQL and RabbitMQ versions across environments where practical.
- Build the same application artifact for all runtime environments.
- Separate database schema migrations from demonstration and test data.
- Do not introduce dedicated staging infrastructure, Kubernetes, or cloud infrastructure.

---

## 11. TESTING STANDARDS

Use Kotest exclusively for backend tests.

Requirements:

- FunSpec as the default specification style.
- Kotest assertions.
- MockK only where mocking is necessary.
- Testcontainers for PostgreSQL and RabbitMQ integration tests.
- Manage container lifecycles through compatible Kotest hooks or extensions.
- Gradle useJUnitPlatform() is allowed as execution infrastructure.
- Do not use JUnit Jupiter annotations, assertions, engine, or extensions.
- Do not use Mockito.
- Do not use H2.

Testing levels:

1. Domain unit tests.
2. Application use case tests.
3. Persistence integration tests.
4. Messaging integration tests.
5. REST API tests.
6. End-to-end workflow tests.

Domain tests must run without Spring or external infrastructure.

Use real PostgreSQL when testing:

- SQL behavior.
- Transaction rollback.
- Locking.
- Concurrent inventory reservations.
- HTTP idempotency.
- Transactional Outbox.
- Transactional Inbox.

Use real RabbitMQ when testing:

- Routing.
- Publisher confirms.
- Publisher returns.
- Consumer acknowledgements.
- Redelivery.
- Retries.
- Dead-letter queues.

Prefer deterministic tests.

Avoid arbitrary Thread.sleep calls.

Use bounded polling, synchronization primitives, or appropriate test utilities.

Do not weaken assertions or disable tests to obtain a successful build.

Do not execute automated tests before Phase 05.

---

## 12. EXPLICIT EXCLUSIONS

Do not introduce:

- Redis.
- Application-level caching.
- Java Records.
- Kotlin @JvmRecord.
- JUnit Jupiter.
- Mockito.
- H2.
- Microservices.
- Distributed transactions.
- Distributed locks.
- CQRS.
- Event Sourcing.
- Debezium.
- CDC infrastructure.
- Kubernetes.
- Terraform.
- Unnecessary cloud infrastructure.
- Unnecessary frontend state management frameworks.
- Unnecessary abstractions.

Caching may be documented as a potential future optimization based on demonstrated performance requirements.

Redis must not be used as the authoritative mechanism for idempotency.

---

## 13. IMPLEMENTATION EXECUTION STRATEGY

Implement the project in six sequential phases.

Time allocation targets:

- Phase 01: 25 minutes.
- Phase 02: 55 minutes.
- Phase 03: 60 minutes.
- Phase 04: 60 minutes.
- Phase 05: 50 minutes.
- Phase 06: 30 minutes.

Total target: 4 hours and 40 minutes.

Contingency: 20 minutes.

These are planning targets, not guaranteed execution durations.

Create docs/IMPLEMENTATION_STATUS.md.

For each phase, maintain:

- Current status.
- Implementation objectives.
- Completed tasks.
- Remaining tasks.
- Files modified.
- Commands executed.
- Actual build results.
- Actual test results.
- Architectural decisions.
- Deviations.
- Known limitations.
- Remaining blockers.

Use the following validation statuses:

- VERIFIED
- FAILED
- NOT EXECUTED
- DEFERRED TO PHASE 05

Use the following phase statuses:

- NOT STARTED
- IN PROGRESS
- COMPLETED
- COMPLETED WITH LIMITATIONS
- BLOCKED

Before each phase, provide a concise implementation plan.

Execute the phase and its permitted validation checks.

Proceed automatically to the next phase when the previous phase meets its implementation acceptance criteria.

Deferred automated tests must not prevent progression from Phases 01–04.

Do not wait for routine approval between phases.

Stop and request guidance only when encountering:

- A material specification conflict.
- A significant architectural deviation.
- A destructive operation.
- A missing prerequisite that prevents meaningful progress.
- A critical unresolved failure that invalidates subsequent phases.

Do not claim that a build or test passed unless it was actually executed successfully.

If a check cannot be executed, document the exact blocker.

Preserve existing user changes.

Do not push to a remote repository.

Do not automatically commit changes unless explicitly authorized.

Keep all source code, documentation, comments, commit suggestions, and user-facing text in English.

---

# PHASE 01 — PROJECT INITIALIZATION

## Objective

Establish a working, reproducible project foundation before implementing the business workflow.

## Implementation tasks

1. Inspect the repository and development environment.
2. Read all project documentation.
3. Correct obsolete JVM Record requirements.
4. Update the automated test execution policy.
5. Select compatible stable dependency versions.
6. Initialize the Kotlin Spring Boot backend.
7. Configure Gradle Wrapper and Kotlin DSL.
8. Configure the Java 21 toolchain.
9. Configure Kotlin JVM target 21.
10. Establish a minimal modular hexagonal package structure.
11. Configure MapStruct annotation processing.
12. Configure Kotlin JPA compiler support where necessary.
13. Initialize the React, TypeScript, and Tailwind frontend.
14. Configure Docker Compose.
15. Configure PostgreSQL.
16. Configure RabbitMQ.
17. Configure backend and frontend containers.
18. Configure infrastructure health checks.
19. Configure Spring Boot Actuator.
20. Configure local, test, and prod profiles.
21. Configure Flyway.
22. Configure Hibernate schema validation.
23. Disable Open Session in View.
24. Create local demonstration medication data.
25. Configure RabbitMQ publisher confirms and publisher returns.
26. Configure Kotest.
27. Configure Testcontainers.
28. Configure MockK where needed.
29. Create .gitignore.
30. Create .env.example.
31. Create an initial README.
32. Create docs/IMPLEMENTATION_STATUS.md.

## Initial database schema

Create the following tables according to the specification:

- medications
- prescriptions
- prescription_items
- status_history
- workflow_tasks
- outbox_events
- processed_messages
- idempotency_keys

Include appropriate:

- Primary keys.
- Foreign keys.
- Unique constraints.
- Check constraints.
- Indexes.
- Timestamp fields.
- Inventory protection constraints.
- Outbox pending-event indexes.
- Inbox deduplication constraints.
- HTTP idempotency constraints.
- Workflow task uniqueness constraints.

Seed the documented demonstration medications:

- Amoxicillin.
- Ibuprofen.
- Lisinopril.
- Metformin.
- Atorvastatin.

Use the inventory quantities defined in the existing specification.

Do not mix demonstration data with mandatory production schema migrations.

## Permitted validation

Execute:

- Dependency resolution.
- Backend Gradle compilation.
- MapStruct generated-source compilation.
- Flyway migration validation.
- Frontend production build without automated tests.
- Docker Compose configuration validation.
- Docker Compose startup.
- Infrastructure health checks.
- Application health checks.

## Test execution policy

Do not execute automated tests.

Configure the testing infrastructure and optionally create smoke test source code.

Mark automated test validation as DEFERRED TO PHASE 05.

## Acceptance criteria

- Backend compiles using Java 21.
- Gradle Wrapper works.
- MapStruct generated sources compile.
- Frontend builds successfully.
- PostgreSQL is healthy.
- RabbitMQ is healthy.
- Flyway creates the required database schema.
- Hibernate validates configured persistence entities.
- Local demonstration inventory exists.
- Testing dependencies are configured.
- Environment profiles are configured.
- Application startup is reproducible.
- Obsolete JVM Record requirements are removed.
- Automated test execution is deferred.

Do not implement the complete business workflow during this phase.

Update docs/IMPLEMENTATION_STATUS.md before proceeding.

---

# PHASE 02 — DOMAIN, PERSISTENCE AND HTTP IDEMPOTENCY

## Objective

Implement the business domain, application use cases, persistence adapters, inventory consistency, durable HTTP idempotency, and atomic outbox writes.

Do not implement the RabbitMQ publication relay or complete frontend during this phase.

## Domain models

Implement the domain models required by the specification:

- Prescription.
- PrescriptionItem.
- Medication.
- PrescriptionStatus.
- WorkflowTask.
- Relevant value objects.
- Relevant domain events.

Use pure Kotlin.

Keep business invariants inside domain models and domain services.

Use immutable data classes where appropriate.

Do not expose unrestricted copying or mutation that bypasses aggregate invariants.

## Prescription state machine

Implement the documented lifecycle:

RECEIVED → PENDING_APPROVAL → APPROVED → PACKAGING → READY_FOR_PICKUP → CALLED → DELIVERED

Alternative terminal states:

- OUT_OF_STOCK
- REJECTED

Enforce all documented transitions.

Reject invalid transitions.

Prevent:

- Duplicate approval.
- Duplicate stock reservation.
- Duplicate stock release.
- Duplicate preparation completion.
- Duplicate delivery.
- Arbitrary state mutation.
- State regression.

Record successful transitions in status_history.

## Application use cases

Implement:

- Create prescription.
- Reserve medication inventory.
- Retrieve medication catalog.
- Retrieve prescription.
- Approve prescription.
- Reject prescription.
- Start medication preparation.
- Complete medication preparation.
- Call patient.
- Confirm medication delivery.
- Retrieve pending workflow tasks.
- Retrieve patient-safe tracking information.

Define meaningful inbound and outbound ports.

Use application services to orchestrate domain behavior and transaction boundaries.

Avoid generic CRUD abstractions that obscure business operations.

## Persistence adapters

Implement JPA persistence entities separately from domain models.

Use Spring Data JPA and Hibernate exclusively inside persistence adapters.

Implement:

- Prescription persistence.
- Prescription item persistence.
- Medication inventory persistence.
- Workflow task persistence.
- Status history persistence.
- Outbox persistence.
- HTTP idempotency persistence.

Use MapStruct for structural mappings.

Use explicit domain reconstruction factories when required to preserve invariants.

Domain repositories must not extend JpaRepository.

Do not expose persistence entities or Hibernate-specific types through application ports.

Prefer JPQL and ANSI/ISO SQL where practical.

Isolate PostgreSQL-specific queries inside persistence adapters.

Add corrective Flyway migrations if necessary.

Do not modify previously applied migrations when an incremental migration is appropriate.

## Inventory consistency

Implement atomic inventory reservation.

Requirements:

- Validate medication identifiers.
- Validate positive quantities.
- Reject duplicate medication lines according to the specification.
- Lock inventory rows in a deterministic medication ID order.
- Use pessimistic locking or an equivalent demonstrably atomic persistence operation.
- Validate availability for every requested medication before reserving any stock.
- Never allow negative inventory.
- Never partially reserve a multi-medication prescription.
- Release reserved stock when a prescription is rejected.
- Never release reserved stock more than once.
- Do not decrement stock again when delivering an already reserved prescription.

Persist the OUT_OF_STOCK business outcome according to the specification.

Use database constraints as additional protection against invalid inventory values.

Keep inventory reservation and prescription creation within the same transaction.

## Persistent HTTP idempotency

Implement durable prescription creation idempotency using idempotency_keys.

Use the documented Idempotency-Key contract.

Requirements:

- Validate the key.
- Scope the key to the operation and authenticated caller when such identity exists.
- Generate a deterministic SHA-256 hash of the normalized, validated request.
- Make the idempotency claim atomic under concurrent requests.
- Do not use a check-then-insert implementation.
- Use database uniqueness constraints.
- Identical requests with the same key return the original persisted result.
- Reusing the same key with a different request returns a conflict.
- Failed transactions must not permanently consume the key.
- Concurrent duplicate submissions must create only one prescription.
- Replays must not reserve additional inventory.
- Replays must not generate duplicate outbox events.

Persist the original application result needed to reproduce the documented HTTP status and response.

Keep HTTP framework types outside the application core.

The following operations must share the same PostgreSQL transaction:

1. Idempotency claim.
2. Prescription creation.
3. Inventory reservation.
4. Status history.
5. Outbox event creation where applicable.
6. Successful idempotency result persistence.

Do not use Redis or an in-memory cache for idempotency.

## Transactional Outbox writes

Implement the outbox persistence port and adapter.

Every durable workflow event must be written to outbox_events in the same transaction as the corresponding business operation.

Use stable event identifiers.

Do not publish directly to RabbitMQ from transactional business use cases.

Prescription approval must atomically persist:

- Prescription status.
- Completed approval task.
- Status history.
- prescription.approved outbox event.

Prescription rejection must atomically persist:

- Rejected status.
- Released inventory.
- Completed approval task.
- Status history.
- Any required durable outbox event.

Only create workflow events that have a documented routing and consumption requirement.

Stock release following rejection must remain a synchronous PostgreSQL transaction.

## Transaction boundaries

Keep transaction coordination at application use case boundaries.

If a transaction port or transactional decorator is used, ensure all participating persistence operations share the same transaction manager and transaction.

Do not introduce independent transactions for outbox, inbox, or idempotency operations.

Ensure exceptions propagate appropriately to trigger rollback.

Ensure concurrent workflow actions lock or otherwise protect the affected aggregate before validating and changing its state.

## Permitted validation

- Compile the backend.
- Verify generated MapStruct sources compile.
- Validate database migrations.
- Review transaction boundaries and architectural dependencies.
- Resolve compilation errors.

## Test execution policy

Automated test source code may be written, but do not execute automated tests.

Defer all domain, persistence, transaction, and concurrency test execution until Phase 05.

## Acceptance criteria

- Domain and application components are implemented.
- Domain models contain no persistence or transport annotations.
- Persistence adapters implement the required application ports.
- All documented state transitions are enforced by the implementation.
- Inventory reservation and restoration logic is implemented.
- HTTP idempotency is implemented.
- Business changes and outbox writes share transaction boundaries.
- Database migrations succeed.
- Backend compiles successfully.
- Automated correctness verification remains deferred to Phase 05.

Update docs/IMPLEMENTATION_STATUS.md before proceeding.

---

# PHASE 03 — TRANSACTIONAL OUTBOX, INBOX AND RABBITMQ

## Objective

Implement reliable asynchronous workflow processing.

The application must be designed to tolerate:

- Temporary RabbitMQ unavailability.
- Application restarts.
- Duplicate publication.
- Duplicate consumer delivery.
- Consumer processing failures.
- Delayed events.

PostgreSQL remains the authoritative source of truth.

## Event contracts

Implement immutable Kotlin event data classes and a consistent message envelope.

Include where applicable:

- eventId
- eventType
- eventVersion
- aggregateId
- aggregateVersion or sequence when needed
- occurredAt
- payload

Use UUID event identifiers.

Preserve the original event ID across retries.

Use explicit serialization contracts.

Do not serialize JPA entities or complete domain aggregates.

Avoid unnecessary personal or medical information in event payloads.

Keep transport-specific serialization outside the domain.

## RabbitMQ topology

Configure the topic exchange:

pharmacy.events

Configure durable queues:

- pharmacy.approval.queue
- pharmacy.packaging.queue
- pharmacy.delivery.queue

Configure the documented bindings:

- prescription.stock.reserved → approval queue
- prescription.approved → packaging queue
- prescription.packaged → delivery queue

Add other event bindings only when a documented consumer requires them.

Configure appropriate:

- Dead-letter exchanges.
- Dead-letter queues.
- Routing keys.
- Retry configuration.
- Consumer acknowledgement behavior.
- Publication timeouts.

Use persistent messages and durable topology.

Centralize queue names and routing keys.

Stock release following prescription rejection remains a synchronous PostgreSQL transaction.

## Transactional Outbox relay

Implement a scheduled outbox publisher.

Requirements:

- Read unpublished events from PostgreSQL.
- Process events in small bounded batches.
- Use deterministic ordering.
- Prevent concurrent relay workers from claiming the same row.
- Use SELECT FOR UPDATE SKIP LOCKED or an equivalent correct strategy.
- Isolate PostgreSQL-specific queries inside persistence adapters.
- Publish using the existing immutable event ID.
- Use correlated publisher confirms.
- Enable publisher returns.
- Enable mandatory routing.
- Apply bounded publication confirmation timeouts.
- Mark events as published only after a positive publisher confirmation and verification that the message was not returned as unroutable.
- Record failed publication attempts.
- Apply bounded exponential backoff.
- Preserve unpublished events across application restarts.
- Do not silently discard events after retry exhaustion.
- Make persistent failures observable and recoverable.

For the MVP, a short transaction with row locking during bounded publication is acceptable.

If using a lease-based strategy, ensure expired claims can be recovered after application failure.

Ensure failure-attempt metadata is persisted correctly and is not inadvertently rolled back with the failed publication operation.

Do not hold unrelated business locks while performing RabbitMQ network operations.

Do not introduce a separate relay service, Debezium, CDC infrastructure, or distributed locks.

## Publication failure semantics

Correctly handle:

- RabbitMQ unavailable.
- Connection interrupted.
- Publisher confirmation timeout.
- Negative acknowledgement.
- Unroutable message.
- Application failure after broker confirmation but before outbox update.

The final scenario may cause duplicate publication.

This is expected.

Do not mark an event as published based solely on a successful convertAndSend invocation.

Retries must reuse the original event ID.

## Transactional Inbox

Implement durable consumer deduplication using processed_messages.

Use a unique constraint on:

consumer_name + event_id

Claim the event atomically using INSERT ON CONFLICT DO NOTHING or an equivalent concurrency-safe persistence operation.

The inbox claim and corresponding consumer business operation must share the same PostgreSQL transaction.

If consumer processing fails, roll back:

- Inbox claim.
- Workflow task creation.
- Any related business changes.

If the event was already processed successfully, skip the business operation and acknowledge the message.

Do not use Redis, an in-memory set, or a cache as the authoritative deduplication mechanism.

## RabbitMQ consumers

Implement consumers for:

- Approval workflow.
- Packaging workflow.
- Delivery workflow.

Consumers receive events and create the corresponding durable workflow tasks.

RabbitMQ messages must not remain unacknowledged while waiting for a human employee to complete a task.

Persist the workflow task and acknowledge the message after successful transaction commit.

Use unique workflow task constraints and domain state validation as additional protection against duplicate or stale events.

Validate event types and versions.

Handle out-of-order events according to the documented workflow semantics.

Do not assume global message ordering across queues.

Do not regress prescription status due to delayed events.

## Acknowledgement and retry

Use acknowledgement semantics that guarantee database commit occurs before message acknowledgement.

For example, the RabbitMQ listener invokes a separate transactional application service and acknowledges the message only after that service returns successfully.

Ensure transaction proxy behavior actually provides this guarantee.

Implement bounded retries for transient consumer failures.

Send permanently failing or invalid messages to an appropriate dead-letter queue.

Avoid infinite immediate requeue loops.

Document how dead-letter messages can be inspected and safely replayed while preserving event IDs.

## Observability

Provide useful structured logs containing:

- eventId
- eventType
- aggregateId
- consumer name
- publication attempt
- publication outcome
- retry outcome

Do not log sensitive prescription details, tracking tokens, or credentials.

Expose appropriate infrastructure health checks.

Provide a simple means to inspect pending outbox events and persistent failures.

Avoid dedicated monitoring infrastructure.

## Permitted validation

- Compile the backend.
- Validate RabbitMQ configuration.
- Verify infrastructure startup.
- Review event contracts.
- Review transaction boundaries.
- Review acknowledgement semantics.
- Resolve compilation errors.

## Test execution policy

Do not execute automated tests.

Defer messaging, duplicate delivery, retry, failure recovery, Outbox, and Inbox automated testing until Phase 05.

## Acceptance criteria

- Required RabbitMQ topology is configured.
- Transactional Outbox relay is implemented.
- Publisher confirms and mandatory routing are implemented.
- Transactional Inbox is implemented.
- Consumer acknowledgement is designed to occur after database commit.
- Retry and dead-letter behavior is implemented.
- Workflow task creation is implemented.
- Backend compiles successfully.
- Automated reliability verification remains deferred.

Update docs/IMPLEMENTATION_STATUS.md before proceeding.

---

# PHASE 04 — PATIENT AND STAFF INTERFACES

## Objective

Complete the backend REST API and frontend implementation.

Deliver a complete, usable end-to-end pharmacy prescription workflow.

The patient is the primary user.

Prioritize accessibility, usability, clarity, and reliable state representation.

## REST API

Implement the REST controllers and endpoints defined in docs/SPEC.md and docs/ARCHITECTURE.md.

Support:

- Retrieve medication catalog.
- Create prescriptions.
- Retrieve prescription details for staff.
- Retrieve pending approval tasks.
- Approve prescriptions.
- Reject prescriptions.
- Retrieve pending packaging tasks.
- Start medication preparation.
- Complete medication preparation.
- Retrieve ready-for-collection tasks.
- Call patient ticket numbers.
- Confirm medication delivery.
- Retrieve patient-safe tracking information.
- Subscribe to real-time prescription status updates.

Use documented endpoint names and HTTP response contracts.

Use REST over HTTP with JSON.

SSE is the complementary transport for live tracking.

## Controller architecture

Controllers are inbound adapters.

Use immutable Kotlin data classes for request and response DTOs.

- Use val properties.
- Do not use Java Records or @JvmRecord.
- Apply Jakarta Bean Validation where appropriate.
- Use MapStruct for structural mappings between transport and application representations.
- Keep mapping configuration outside the application core.
- Delegate business behavior to application use cases.
- Do not inject Spring Data JPA repositories directly into controllers.
- Do not expose persistence entities.
- Do not duplicate domain validation inside controllers.

Use explicit mapping for transformations involving domain invariants or semantic decisions.

Use centralized exception handling and consistent ProblemDetail responses.

Return appropriate HTTP statuses for invalid input, missing resources, idempotency conflicts, and invalid state transitions.

## HTTP idempotency integration

Connect the REST prescription creation endpoint to the persistent idempotency implementation.

Accept the Idempotency-Key header according to the specification.

Ensure:

- Identical replays reproduce the original documented HTTP response.
- Conflicting payloads using the same key return HTTP 409.
- Concurrent duplicate submissions cannot create duplicate prescriptions.
- The frontend retains the same key when retrying the same submission after a network failure.
- A materially changed request receives a new key.

Disabling the submit button is a usability improvement, not a substitute for backend idempotency.

## Patient tracking and privacy

Provide a patient tracking page accessible through an opaque, sufficiently unpredictable tracking token.

The public ticket number is for identification in the pharmacy, not an authorization credential.

Do not allow prescription details to be retrieved merely by guessing a ticket number or sequential identifier.

Patient-facing responses should expose only information needed to track progress and collect medication.

Do not expose:

- Internal database identifiers.
- Staff-only notes.
- Inventory information.
- Internal workflow errors.
- Other patients' data.
- Unnecessary medication or prescription details.

Use appropriate cache-control headers for patient tracking responses.

Avoid leaking tracking tokens through application logs, third-party analytics, or referrer headers.

For the challenge, staff authentication may remain outside scope if explicitly permitted by the specification.

Document this limitation.

Do not describe an unauthenticated staff interface as production-ready.

## Server-Sent Events

Implement SSE for patient status updates.

Requirements:

- Validate the tracking token.
- Send an authoritative current status snapshot when connecting.
- Publish updates only for committed state changes.
- Ensure events correspond to the correct prescription.
- Include a monotonic state version or equivalent mechanism to prevent stale updates from regressing the UI.
- Send heartbeats when appropriate.
- Clean up disconnected subscribers.
- Support automatic client reconnection.
- Retrieve the authoritative current state after reconnection.
- Display a clear reconnecting or disconnected state in the frontend.
- Handle application restart without permanently losing patient progress.

Do not introduce Redis Pub/Sub, WebSockets, or external streaming infrastructure.

An in-process SSE subscription mechanism is acceptable for the single-instance MVP.

Ensure a missed in-process notification cannot leave the patient permanently displaying stale information.

Use a simple database-backed reconciliation mechanism or bounded refresh fallback if necessary.

Document the single-instance limitation.

## Frontend implementation

Use React, TypeScript, and Tailwind CSS.

Create a clean, consistent, responsive interface.

Provide three primary experiences.

### Patient interface

- Mobile-first tracking page.
- Prominent ticket number.
- Current prescription status.
- Human-readable status explanation.
- Progress indicator or timeline.
- Live connection status.
- Clear collection instruction after the patient is called.
- Accessible loading states.
- Accessible error states.
- Rejected prescription state.
- Out-of-stock state.
- Completed collection confirmation.

Do not display speculative waiting times.

Do not require the patient to create an account.

### Pharmacist interface

- Prescription registration form.
- Medication selection and quantity inputs.
- Validation and submission feedback.
- Pending approval queue.
- Approve and reject actions.
- Ready-for-collection queue.
- Call patient action.
- Confirm delivery action.

### Packaging staff interface

- Pending preparation queue.
- Medication items and quantities.
- Start preparation action.
- Complete preparation action.
- Appropriate pending and completed feedback.

The UI must reflect persisted workflow state rather than maintaining an independent business state machine.

## UX requirements

Use English for all interface text.

Provide:

- Clear visual hierarchy.
- Accessible contrast.
- Keyboard navigation.
- Semantic HTML.
- Explicit form labels.
- Responsive layout.
- Useful empty states.
- Loading indicators.
- Actionable error messages.
- Consistent status terminology.
- Prevention of accidental repeated actions.
- Appropriate confirmation for irreversible staff operations.

Do not spend substantial time on animations or decorative functionality.

Prioritize the complete patient journey.

## Frontend architecture

Organize frontend code by feature.

Keep API calls and transport types separate from visual components.

Centralize API configuration.

Use a simple state management strategy appropriate to the application size.

Do not introduce Redux or additional frontend infrastructure without a demonstrated requirement.

Avoid hardcoded backend URLs that break Docker Compose deployment.

Prefer same-origin routing through the frontend reverse proxy where practical.

Ensure proxy configuration supports SSE without buffering the event stream.

## Permitted validation

- Compile the backend.
- Compile the frontend.
- Build frontend production assets.
- Verify Docker Compose startup.
- Verify application health endpoints.
- Review REST contracts and frontend integration.
- Resolve compilation and configuration errors.

## Test execution policy

Do not execute automated tests.

Do not begin formal integration, resilience, or end-to-end test execution during this phase.

Complete all required backend and frontend implementation before proceeding.

## Acceptance criteria

- All required REST endpoints are implemented.
- Controllers use immutable Kotlin DTOs.
- Domain and persistence boundaries remain intact.
- Patient tracking interface is implemented.
- Pharmacist interface is implemented.
- Packaging interface is implemented.
- SSE and reconnection behavior are implemented.
- Patient data isolation mechanisms are implemented.
- All required staff actions are implemented.
- Backend and frontend compile successfully.
- Application infrastructure starts successfully.
- All required backend and frontend functionality is ready for formal validation.

Update docs/IMPLEMENTATION_STATUS.md before proceeding.

---

# PHASE 05 — INTEGRATION AND RESILIENCE TESTING

## Objective

Execute the dedicated automated testing phase after completing all required backend and frontend implementation.

This is the first phase in which automated tests may be executed.

The primary objective is to verify architectural guarantees and business correctness through executable tests and fix material defects.

Do not add unrelated product features.

## Testing framework

Use:

- Kotest FunSpec.
- Kotest assertions.
- MockK only where necessary.
- Real PostgreSQL Testcontainers.
- Real RabbitMQ Testcontainers.

Do not use JUnit Jupiter, Mockito, or H2.

Gradle useJUnitPlatform() is allowed.

Complete any missing automated test implementations before executing the relevant suites.

## Architectural verification

Review package boundaries and dependencies.

Verify:

- Domain independence from frameworks.
- Proper inbound and outbound ports.
- Immutable Kotlin DTOs.
- Separation of domain models and persistence entities.
- MapStruct mappings.
- Spring Data repositories isolated inside adapters.
- Flyway schema ownership.
- Hibernate schema validation only.
- Open Session in View disabled.
- Java 21 toolchain configured correctly.
- Local, test, and prod profile isolation.

Add lightweight automated architectural boundary checks where practical.

## Domain testing

Test:

- Valid prescription state transitions.
- Invalid prescription state transitions.
- Empty prescriptions.
- Invalid medication identifiers.
- Invalid quantities.
- Duplicate medication lines.
- Insufficient stock.
- Partial inventory reservation prevention.
- Rejection and stock restoration.
- Repeated rejection.
- Repeated approval.
- Repeated delivery.
- Stale workflow actions.

Assert business invariants and final persisted state where applicable.

## Persistence testing

Test:

- MapStruct mappings.
- JPA persistence adapters.
- Flyway migrations.
- Database constraints.
- Transaction boundaries.
- Transaction rollback.
- Persistence reconstruction of domain models.

Use real PostgreSQL for database integration tests.

## Inventory concurrency testing

Use real PostgreSQL integration tests.

Test multiple concurrent requests competing for the same medication inventory.

Include prescriptions containing multiple medications.

Verify:

- Inventory never becomes negative.
- Successful reservations do not exceed available stock.
- Failed reservations leave inventory unchanged.
- Stock reservations are atomic.
- Rejection restores inventory exactly once.
- Concurrent transactions do not bypass business invariants.
- Lock acquisition order is deterministic.

Use separate transaction boundaries and database connections for concurrent operations.

Coordinate competing operations using synchronization primitives.

Do not rely on arbitrary sleep intervals.

## HTTP idempotency testing

Test:

- Same key and same request.
- Same key and different request.
- Concurrent identical requests.
- Concurrent conflicting requests.
- Failure after claiming the idempotency key.
- Failure after reserving inventory.
- Successful commit followed by a simulated lost HTTP response.
- Replay after application restart where practical.

Verify:

- Exactly one prescription is created for the same successful idempotent operation.
- Inventory is reserved only once.
- Required outbox events are created only once.
- The original successful result is reproducible.
- Failed transactions do not leave permanent incomplete claims.

## Transactional Outbox testing

Test:

- Successful business commit and outbox insertion.
- Forced exception before commit.
- Database rollback after outbox insertion.
- RabbitMQ unavailable during publication.
- RabbitMQ recovery.
- Publisher negative acknowledgement.
- Publisher confirmation timeout.
- Unroutable message.
- Simulated failure after broker confirmation and before outbox update.
- Retry with the original event ID.
- Concurrent outbox publishers if supported by the implementation.

Verify:

- Business state and outbox writes are atomic.
- Unpublished events remain recoverable.
- Events are never marked published without the required confirmation.
- Duplicate publication is handled safely.
- Persistent failures are observable.
- There is no unsafe direct publish from transactional business use cases.

Use deterministic fault injection at appropriate adapter boundaries where reproducing a specific crash is impractical.

Clearly distinguish simulated failures from real infrastructure failure tests.

## Transactional Inbox testing

Test:

- First delivery.
- Sequential duplicate delivery.
- Concurrent duplicate delivery.
- Failure after inbox claim but before business operation completion.
- Failure after business mutation but before database commit.
- Redelivery after commit.
- Delayed or stale events.
- Unsupported event versions.
- Permanently failing messages.

Verify:

- Inbox claims and business effects are atomic.
- Duplicate events do not duplicate workflow tasks.
- Consumer acknowledgement occurs after successful commit.
- Failed transactions remain eligible for retry.
- Permanently failing messages reach the configured dead-letter queue.
- There are no infinite immediate retry loops.

## REST API testing

Test:

- Request validation.
- HTTP response contracts.
- Error responses.
- Idempotency-Key behavior.
- Invalid state transitions.
- Unknown tracking tokens.
- Patient tracking data isolation.
- Duplicate staff actions.

## SSE testing

Test:

- Authoritative initial snapshot.
- Updates following committed state changes.
- No updates representing rolled-back state changes.
- Correct prescription routing.
- Disconnection.
- Reconnection.
- Stale update prevention.
- Application restart and authoritative state recovery.

## End-to-end workflow testing

Execute the complete workflow through the REST API and actual frontend where practical.

Cover the successful patient journey:

1. Pharmacist registers a prescription.
2. Inventory is reserved.
3. Approval task becomes available.
4. Pharmacist approves.
5. Packaging task becomes available.
6. Packaging staff starts preparation.
7. Packaging staff completes preparation.
8. Delivery task becomes available.
9. Pharmacist calls the patient.
10. Patient receives the collection instruction.
11. Pharmacist confirms delivery.
12. Patient sees the completed state.

Also cover:

- Insufficient stock.
- Rejected prescription.
- Concurrent duplicate actions.
- Delayed RabbitMQ processing.
- Application restart with pending outbox events.
- Patient status tracking.
- SSE connection interruption and reconnection.
- Patient isolation using invalid or unrelated tracking tokens.

Do not bypass RabbitMQ or database-backed workflow tasks merely to make the demonstration work.

Do not report manual browser tests as automated tests.

Do not report unexecuted scenarios as successful.

## Security and configuration review

Check:

- No committed secrets.
- Production credentials are externalized.
- No unsafe production defaults.
- Tracking tokens are not logged.
- Patient tracking does not expose unrelated prescription data.
- Request payloads are validated.
- Database operations are parameterized.
- Error responses do not leak stack traces or credentials.
- CORS configuration is appropriately restricted where relevant.
- Demo data cannot be enabled accidentally in production.

Document limitations of unauthenticated staff endpoints.

Do not describe the MVP as suitable for real clinical deployment.

## Build and operational validation

Execute the relevant commands, including:

- Backend Gradle clean build.
- Complete Kotest suite.
- PostgreSQL integration tests.
- RabbitMQ integration tests.
- Frontend dependency installation using its lockfile.
- Frontend automated tests where configured.
- Frontend production build.
- Docker Compose configuration validation.
- Docker Compose application startup.
- Health endpoint checks.
- Flyway migration validation.
- Application restart checks.

Do not delete persistent development data or Docker volumes without explicit approval.

Use isolated test infrastructure for destructive failure scenarios.

## Defect remediation

Prioritize findings:

P0:

- Data corruption.
- Stock inconsistency.
- Lost workflow events.
- Serious privacy exposure.
- Application startup failure.

P1:

- Broken required workflow.
- Duplicate processing.
- Invalid state transitions.
- Unreliable patient tracking.
- Material transaction boundary defects.

P2:

- Maintainability issues.
- Non-blocking UX defects.
- Optional improvements.

Fix P0 and P1 issues first.

Fix P2 issues only when time permits and changes do not introduce unnecessary risk.

Run regression tests after fixes.

Execute the complete test suite after defect remediation.

Do not disable tests, remove assertions, or weaken requirements to achieve a green build.

## Acceptance criteria

- Complete required workflow is operational.
- Backend and frontend builds succeed.
- Required Kotest tests pass.
- Transactional guarantees are demonstrated through executable tests.
- Inventory concurrency protection is verified.
- HTTP idempotency is verified.
- Consumer idempotency is verified.
- Outbox recovery is verified.
- Patient tracking reconnects correctly.
- No unresolved known P0 defects.
- Remaining limitations are explicitly documented.

## Phase 05 report

Provide a verification matrix containing:

- Scenario.
- Test or command used.
- Expected result.
- Actual result.
- Status: VERIFIED, FAILED, or NOT EXECUTED.

Also report:

- Total executed tests.
- Passed tests.
- Failed tests.
- Skipped tests.
- Defects discovered.
- Defects fixed.
- Remaining P0, P1, and P2 issues.
- Relevant command output.
- Known limitations.

Update docs/IMPLEMENTATION_STATUS.md before proceeding.

---

# PHASE 06 — DOCUMENTATION AND FINAL REVIEW

## Objective

Prepare a professional, reproducible, maintainable, and technically defensible submission.

Do not introduce new product features or perform unnecessary architectural rewrites.

## Specification alignment

Compare the actual implementation against:

- AGENTS.md
- INTENT.md
- docs/REQUIREMENTS.md
- docs/SPEC.md
- docs/ARCHITECTURE.md
- docs/ENVIRONMENTS.md

Ensure documentation accurately reflects the implementation.

Do not silently remove unmet requirements to make the project appear complete.

Document differences, incomplete requirements, and known limitations explicitly.

Confirm obsolete Java Record and @JvmRecord requirements are removed.

## README

Create a professional README.md in English.

Include:

- Project overview.
- Patient-first product objective.
- Actual technology stack and dependency versions.
- Prerequisites.
- Quick-start instructions.
- Docker Compose startup.
- Backend and frontend development instructions.
- Testing instructions.
- Testcontainers prerequisites.
- Environment configuration.
- Environment variables.
- Database migration strategy.
- Demonstration data.
- Project structure.
- Architectural overview.
- REST API overview.
- Known limitations.
- Deliberate MVP trade-offs.

The evaluator should be able to clone the repository and start the application using documented commands.

Prefer:

docker compose up --build

Document the actual application URL, health endpoint, and RabbitMQ management interface if enabled.

Clearly identify demonstration credentials as local-only credentials.

Include screenshots of the actual application if available.

Do not fabricate application screenshots.

## Architectural rationale

Document the reasons for the following decisions.

### Modular monolith

Explain why a modular monolith was selected to avoid unnecessary architectural and operational complexity in a small project with a limited implementation timebox.

Explain clear module boundaries, simplified deployment, local transactions, and the absence of a demonstrated need for microservices.

### Hexagonal Architecture

Explain the separation between domain models, application use cases, ports, and infrastructure adapters.

Explain why the domain does not depend on Spring, Hibernate, JPA, RabbitMQ, or HTTP.

### Java 21 and Kotlin

Explain Java 21 LTS as a mature JVM baseline and Kotlin as the primary language.

Explain immutable Kotlin data classes for transport contracts.

Do not describe the project as using Java Records.

### Persistence

Explain Hibernate as the JPA provider, Flyway-managed migrations, and MapStruct-based mapping.

Explain why standard JPA, JPQL, and ANSI/ISO SQL are preferred where practical.

Identify PostgreSQL-specific features required for correctness.

Do not claim complete database portability.

### Transactional Outbox

Explain the PostgreSQL/RabbitMQ dual-write problem.

Explain atomic business state and outbox persistence, publication confirmations, and recovery.

### Transactional Inbox

Explain duplicate delivery and atomic consumer deduplication.

Explain why at-least-once delivery with idempotent processing is more realistic than claiming exactly-once delivery.

### HTTP idempotency

Explain protection against duplicate client submissions and network retries.

### Inventory concurrency

Explain pessimistic locking, deterministic lock acquisition order, atomic multi-medication reservation, and stock restoration.

### Cache strategy

Explain why Redis and application-level caching were excluded.

PostgreSQL provides the required transactional guarantees without additional infrastructure.

Describe caching as a future optimization only if justified by measured performance requirements.

### Real-time communication

Explain why SSE is appropriate for one-directional prescription status updates.

Document reconnect behavior and the single-instance subscription limitation.

### Environment strategy

Explain profile isolation, Testcontainers, externalized credentials, and reproducible local startup.

## Architecture diagrams

Create concise Mermaid diagrams where supported by Markdown.

Include:

1. System context diagram.
2. Hexagonal application architecture.
3. Prescription state machine.
4. Transactional Outbox publication sequence.
5. Transactional Inbox consumption sequence.
6. Database relationships.

Ensure diagrams reflect the actual implementation.

Do not depict unimplemented infrastructure or nonexistent services.

## API documentation

Document the actual REST endpoints.

Include:

- HTTP method.
- Endpoint.
- Request body where applicable.
- Response body where applicable.
- Relevant HTTP statuses.
- Idempotency-Key usage.
- Patient tracking token requirements.
- SSE subscription behavior.

Provide representative curl examples using demonstration data or dynamically obtained identifiers.

Do not publish real credentials or sensitive tokens.

## Code quality review

Inspect the complete repository.

Check for:

- Unused dependencies.
- Dead code.
- Temporary debugging code.
- Unnecessary abstractions.
- Duplicated business logic.
- Incorrect architectural dependencies.
- Hardcoded credentials.
- Machine-specific file paths.
- Incorrect transaction propagation.
- Unsafe repository usage.
- Direct RabbitMQ publication inside business transactions.
- Inadequate consumer acknowledgement handling.
- Obsolete JVM Record requirements.
- JUnit Jupiter or Mockito usage.
- Redis or other excluded infrastructure.

Make small, justified corrections.

Avoid broad refactoring that risks destabilizing a working application.

## Repository hygiene

Ensure the repository includes:

- Gradle Wrapper.
- Dependency declarations.
- Frontend lockfile.
- Dockerfiles.
- Docker Compose configuration.
- Flyway migrations.
- Environment configuration templates.
- .gitignore.
- README.
- Project specification.
- Source code.
- Automated tests.
- Implementation status report.

Exclude generated binaries, build directories, node_modules, IDE-specific local files, logs, database volumes, and secrets.

Preserve relevant project configuration.

Review git status and diffs.

Do not push to a remote repository.

Do not rewrite Git history or perform destructive Git operations.

## Technical demonstration guide

Create docs/DEMO.md.

Include a short demonstration sequence suitable for a technical interview:

1. Start the application.
2. Show the medication inventory.
3. Register a prescription.
4. Open the patient tracking page.
5. Approve the prescription.
6. Prepare the medication.
7. Call the patient.
8. Confirm delivery.
9. Demonstrate duplicate request protection.
10. Demonstrate an Outbox recovery scenario if it has been verified and can be reproduced safely.

Include a brief explanation of architecture and important trade-offs.

Explain what additional work would be required for production deployment, including staff authentication, authorization, privacy, monitoring, and operational procedures.

## Final validation

Review Phase 05 test results.

If implementation code changes during Phase 06:

- Execute relevant regression tests.
- Execute the complete test suite when necessary.
- Update the verification report.

If no implementation code changes are made, rely on the verified Phase 05 results without claiming they were executed again.

Verify documented startup instructions against the actual repository.

If a check cannot be executed, document the exact blocker.

Do not claim production readiness, full security, or exactly-once delivery.

## Final acceptance criteria

- The repository is understandable without external instructions.
- Startup and test commands are documented.
- The required workflow is operational.
- Documentation matches actual behavior.
- Technical decisions are justified.
- Known limitations are transparent.
- Tests and build results are reported accurately.
- No secrets or unnecessary generated files are included.
- The solution remains within the intended MVP scope.

---

# FINAL DELIVERY REPORT

After completing all six phases, provide a structured final report containing:

1. Executive implementation summary.
2. Completed requirements.
3. Partially completed or missing requirements.
4. Final architecture.
5. Actual technology versions.
6. Repository structure.
7. Startup instructions.
8. Testing instructions.
9. Final build results.
10. Total executed automated tests.
11. Passed, failed, and skipped tests.
12. Verified concurrency guarantees.
13. Verified Outbox and Inbox guarantees.
14. Verified HTTP idempotency guarantees.
15. Verified patient tracking behavior.
16. Known bugs and limitations.
17. Security and operational limitations.
18. Deliberate architectural trade-offs.
19. Suggested future improvements.
20. Submission readiness assessment.

Classify the final result as:

- READY FOR SUBMISSION
- READY WITH DOCUMENTED LIMITATIONS
- NOT READY

Justify the classification using actual evidence.

Do not fabricate functionality, test coverage, successful commands, or screenshots.

---

# IMPLEMENTATION ROADMAP

Maintain this checklist in docs/IMPLEMENTATION_STATUS.md:

- [ ] Phase 01 — Project initialization
- [ ] Phase 02 — Domain, persistence & HTTP idempotency
- [ ] Phase 03 — Transactional Outbox, Inbox & RabbitMQ
- [ ] Phase 04 — Patient & staff interfaces
- [ ] Phase 05 — Integration & resilience testing
- [ ] Phase 06 — Documentation & final review

During Phases 01–04, mark automated test execution as DEFERRED TO PHASE 05.

Only mark a phase complete when its implementation acceptance criteria are satisfied.

Do not mark a deferred automated test as passed.

---

# START IMPLEMENTATION

Read the project documentation.

Apply the mandatory specification corrections.

Inspect the development environment.

Create the implementation status document.

Present a concise implementation plan.

Start Phase 01 immediately.

Proceed sequentially through all six phases without waiting for routine approval.

Complete all required backend and frontend implementation before executing automated tests.

Preserve the mandatory architecture and transactional guarantees.

Respect the project timebox.

Prioritize delivering a working, maintainable, patient-first product.

Do not stop after producing a plan.

Implement the application.
