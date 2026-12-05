# Architecture

See `../INTENT.md` for product priorities and `SPEC.md` for the behavioral contract. This file owns technical design.

## Overview
Modular Spring Boot 4 monolith (Kotlin) with PostgreSQL, Flyway, RabbitMQ topic exchange, React/TypeScript frontend and SSE. Docker Compose provides reproducible local infrastructure. Organize by feature: prescription, inventory, approval, fulfillment, delivery, messaging, tracking. Use a simple synchronous HTTP command API and asynchronous task routing. PostgreSQL owns all durable state; RabbitMQ is not a database for human tasks.

## Runtime and deployment baseline
- Backend language: Kotlin; Java 21 (JDK 21 LTS) is the required JVM build and runtime baseline, not a switch to Java source code.
- Configure the Gradle Kotlin JVM toolchain with `kotlin { jvmToolchain(21) }` and align Java compilation and Kotlin JVM target to 21. Use a Java 21-compatible Gradle wrapper, Spring Boot 4, Kotlin and test dependencies.
- Use JDK 21 in backend build/test environments and Java 21 in the backend runtime container. Document the prerequisite in README and verify the build and runtime versions.
- Deploy one Spring Boot 4 backend artifact/process containing business modules organized by feature. PostgreSQL, RabbitMQ and the frontend may run as separate infrastructure/UI containers; they do not imply backend microservices. Enforce module boundaries through explicit application contracts and keep cross-module dependencies acyclic.

## Hexagonal architecture (Ports and Adapters)
Keep the modular monolith and organize by business feature. Within each feature use domain, application and adapters only where needed; shared infrastructure may be centralized. Dependency direction is adapters -> application -> domain. The core owns ports; infrastructure implements them. Do not introduce a separate deployable service or Gradle module for each layer.

- Domain: pure Kotlin models, value objects, invariants, domain errors and domain events where useful. No Spring, Jakarta Persistence, Hibernate, Jackson, HTTP, AMQP or database-specific types/annotations. Domain methods enforce legal transitions and quantities.
- Application: use cases, commands/results and inbound/outbound port interfaces. Coordinate inventory, state, history, task and outbox changes in one transaction. Use a transaction boundary port implemented by Spring TransactionTemplate, or a transactional adapter/decorator; keep Spring transaction mechanics outside the core. All participating persistence adapters must share the same datasource and transaction manager. Do not split atomic operations into independent transactions.
- Inbound adapters: REST controllers over HTTP with immutable JSON request/response DTOs, validation, explicit mapping to commands/results, and consistent HTTP error mapping. SSE is a complementary HTTP streaming endpoint. RabbitMQ listeners deserialize transport events and invoke application use cases; ACK only after commit. Controllers and listeners must not access JPA repositories directly or implement business rules.
- Outbound adapters: implement core repository, outbox, inbox and other infrastructure ports. Persistence uses separate JPA entities, Spring Data JPA repositories and MapStruct-generated mappers. Messaging uses AMQP transport DTOs and publisher infrastructure. Wire dependencies in Spring configuration.

Example feature layout (adapt to feature size):

```text
prescription/
  domain/Prescription.kt
  application/
    port/in/CreatePrescriptionUseCase.kt
    port/out/PrescriptionRepository.kt
    service/CreatePrescriptionService.kt
  adapter/
    in/web/PrescriptionController.kt
    in/web/dto/CreatePrescriptionRequest.kt
    in/web/dto/PrescriptionResponse.kt
    out/persistence/PrescriptionEntity.kt
    out/persistence/PrescriptionJpaRepository.kt
    out/persistence/PrescriptionPersistenceAdapter.kt
    out/persistence/PrescriptionMapper.kt
```

Current backend package layout:

```text
prescription/
  domain/                                  # Framework-independent models
    exception/                             # Domain invariant and transition failures
  application/
    model/                                 # Commands, results and workflow actions
    exception/                             # Application-level failures (not-found, idempotency conflict)
    port/outbound/                         # Persistence and transaction contracts
    usecase/                               # Application services
  adapter/inbound/web/
    *Controller.kt                        # HTTP endpoints only
    dto/                                   # Immutable request/response data classes
    mapper/                                # MapStruct HTTP mappings
    advice/                                # Centralized HTTP error mapping
  adapter/outbound/persistence/            # PostgreSQL/JPA outbound adapters
infrastructure/
  config/                                  # Spring bean wiring
  messaging/                               # RabbitMQ topology and infrastructure config
  persistence/entity/                      # JPA entities
messaging/
  application/model/                       # Event handling command
  application/port/outbound/               # Inbox contract
  application/usecase/                     # Event handler
  adapter/outbound/persistence/            # Outbox relay and inbox adapter
```

Keep controller source files focused on endpoint declarations. DTOs, MapStruct interfaces, exception advice, and Spring bean configuration have their own packages. Persistence adapters remain under `adapter/outbound/persistence`, since they implement application-owned outbound contracts; JPA entities and shared framework infrastructure live under `infrastructure/`.

Use legal Kotlin package names (e.g. `inbound`, `outbound` instead of `in`, `out` in package declarations). Use MapStruct-generated mappings for structural conversions; use explicit Kotlin mapping functions for domain reconstruction and invariants where needed. Application commands/results are transport-independent; never pass HTTP DTOs, JPA entities, Spring Data Page, EntityManager or AMQP Message across core boundaries. Keep ports use-case oriented; avoid generic CRUD abstractions and unnecessary one-interface-per-class scaffolding.

## Persistence isolation and SQL portability
Use JPA/Hibernate for ordinary relational persistence, keeping all ORM annotations, associations, lazy loading, queries, lock implementation and repository implementations inside persistence adapters. Map to detached domain models while the persistence context is available; disable Open Session in View. Use explicit fetch plans when needed, and avoid returning managed entities outside the adapter. Flyway owns schema evolution; Hibernate validates rather than generates schema. Use standard JPA APIs and JPQL for ordinary queries, preferring ANSI/ISO SQL for native queries where practical. Bind parameters; never concatenate untrusted input into SQL.

PostgreSQL remains the supported database for this challenge. Portability is a design goal, not a claim that migrations or concurrency behavior work unchanged on other engines. Preserve correctness over superficial portability: PostgreSQL `ON CONFLICT DO NOTHING`, `FOR UPDATE SKIP LOCKED`, JSONB, partial indexes, UUID/timestamp types and sequence syntax may be required by the existing design. Confine these to persistence adapters and Flyway migrations, document each dialect dependency, and keep the core interfaces database-independent. Do not replace atomic deduplication with check-then-insert, or weaken locking to avoid vendor syntax. A future database migration requires equivalent dialect implementations, schema migrations and real concurrency/transaction tests. Do not implement multiple database dialects for the MVP.

## State machine
RECEIVED -> PENDING_APPROVAL -> APPROVED -> PACKAGING -> READY_FOR_PICKUP -> CALLED -> DELIVERED. RECEIVED -> OUT_OF_STOCK; PENDING_APPROVAL -> REJECTED. RECEIVED may exist only inside the creation transaction; history can record it. Terminal states: OUT_OF_STOCK, REJECTED, DELIVERED. Lock prescription before commands and require expected state and open task, returning 409 for conflicting transitions. No automatic call when packaging completes.

Stock reservation decrements available stock in creation transaction. Lock medication rows in sorted ID order, verify all before decrementing. On rejection restore reserved stock in the same transaction as status change and history. On delivery do not decrement again. No asynchronous inventory release: this deliberately supersedes the earlier proposed inventory queue to avoid unnecessary inconsistency.

## Data model
- medications(id, name, description, available_stock CHECK >= 0)
- prescriptions(id UUID PK, ticket_number UNIQUE, tracking_token UNIQUE, status, version, created_at, updated_at)
- prescription_items(prescription_id, medication_id, quantity CHECK > 0, composite PK)
- status_history(id, prescription_id, status, created_at)
- workflow_tasks(id, prescription_id, type APPROVAL/PACKAGING/DELIVERY, status OPEN/COMPLETED, created_at, UNIQUE(prescription_id,type))
- outbox_events(event_id UUID PK, aggregate_id UUID, event_type, payload JSONB, created_at, published_at nullable, attempts default 0, next_attempt_at, last_error nullable). Partial index on (next_attempt_at, created_at) WHERE published_at IS NULL.
- processed_messages(consumer_name, event_id, processed_at, PRIMARY KEY(consumer_name,event_id)): transactional inbox.
- idempotency_keys(scope, idempotency_key UUID, request_hash CHAR(64), resource_id UUID nullable, response_status integer nullable, response_body JSONB nullable, created_at TIMESTAMPTZ, PRIMARY KEY(scope,idempotency_key)).

Use timestamps with timezone. Ticket number from database sequence. Random UUID tracking token separate from internal ID. Do not expose private tokens in broker payloads or public displays.

## Messaging contract
Durable topic exchange `pharmacy.events`, durable queues and persistent messages. Event envelope: eventId, prescriptionId, eventType, occurredAt, schemaVersion=1. Use eventId as AMQP message ID. No patient personal data.

| Routing key | Destination | Consumer effect |
|---|---|---|
| prescription.stock.reserved | pharmacy.approval.queue | Create approval task |
| prescription.approved | pharmacy.packaging.queue | Create packaging task |
| prescription.packaged | pharmacy.delivery.queue | Create delivery task |

Other state transitions do not need broker messages unless they have an actual consumer. Rejection releases stock synchronously. Staff commands complete their existing task and change state atomically. Consumers only create task if state is appropriate; stale events are safe no-ops, unexpected states should be diagnosed. Causal task gating means each subsequent staff action requires the previous event's task to have been committed.

## Transactional outbox
A Spring PostgreSQL transaction cannot atomically commit RabbitMQ publication. Never publish directly from a business transaction or rely solely on AFTER_COMMIT listeners. For each routed transition: lock aggregate; validate; update state/history/task; insert outbox event; commit once. Creation also reserves inventory in this transaction. Use same datasource and transaction manager.

Relay: scheduled worker, small batch (or one event at a time for MVP), bounded confirm timeout. In a separate transaction select eligible unpublished event `FOR UPDATE SKIP LOCKED`, publish with mandatory routing, persistent message, correlated publisher confirm and stable event ID. Check both confirm ACK and absence of returned message (using correlated return result). Only then set published_at. On failure keep pending and persist attempts/next_attempt_at/last_error with capped exponential backoff; avoid leaking payload in logs. Keep retrying transient failures. A crash after broker confirmation but before DB commit can duplicate events. Database row locks across network IO are a deliberate MVP trade-off; use small batches and timeouts. Future improvement: leased claims or CDC. Do not silently discard old or failed events. Expose backlog/errors via logs or simple health diagnostics.

Consumer: in one DB transaction insert dedup record using `INSERT ... ON CONFLICT DO NOTHING`; if inserted, validate expected state and create task with unique constraint. Commit before acknowledging. Use a transactional service called from listener (separate Spring bean) so listener returns/ACKs only after commit. On transient error rollback and retry with bounded retries/backoff; route exhausted/permanent failures to a durable DLQ and document inspection/replay procedure. Configure and verify dead-letter routing. Keep dedup records for the demo. No exactly-once claim. Publisher confirms alone do not prove processing or routing; mandatory returns matter. Broker loss or DLQ recovery requires operations beyond normal retry guarantees.

## HTTP idempotency
Require a client-generated UUID `Idempotency-Key` for POST /api/prescriptions. The demo scope is the creation operation (`prescription.create`); production must also scope by authenticated tenant/principal. This is not authentication. Use random keys and do not log them. Validate request shape and key before starting the transaction. Canonicalize valid request by sorting unique medication IDs and quantities (reject duplicate medication lines), then hash deterministic serialization with SHA-256. Equivalent line order must produce the same hash.

Within one PostgreSQL READ COMMITTED transaction, claim `(scope,key)` using `INSERT ... ON CONFLICT DO NOTHING`. Concurrent inserts wait for the winning transaction; if insertion returns zero rows, perform a separate SELECT to read the committed record. If hash differs return 409 without side effects; otherwise replay stored original status and semantic JSON response, not current prescription state. For a newly claimed key, create prescription, reserve stock if available, record history and outbox if applicable, and store resource ID and original response status/body before commit. OUT_OF_STOCK is a persisted business result and is replayed; unexpected failures roll back the key and all business writes. No incomplete key should ever commit. Do not catch a unique constraint exception and continue inside an aborted PostgreSQL transaction. Return the response only after commit. A retry after a lost response must reuse the same key. Frontend generates one key per submission intent, retains it for network retries, and generates a new key only for a deliberate new submission. Staff transition endpoints use locked expected-state checks and unique task constraints; no generic idempotency middleware required.

Keep keys and inbox rows for the demo; document retention as a future operational concern. Stored response includes the private tracking token, so protect the table and never log response bodies or keys. Demo staff endpoints remain unauthenticated; production requires authorization and tenant-scoped keys. Add concurrent same-key, changed-payload, rollback/retry and restart/replay tests with real PostgreSQL.

## Cache decision
No Redis or application-level cache in MVP. PostgreSQL uniqueness and atomic transactions are the authoritative deduplication mechanism for both HTTP and RabbitMQ; cache expiry, eviction and independent writes cannot guarantee these invariants. Never cache stock for reservation decisions. Catalog caching or a confirmed-commit-only positive dedup cache may be evaluated with measured demand, but must not compromise correctness under restore, retention or invalidation. Do not implement these optimizations now. Patient tracking uses no-store responses.

## REST API and SSE (proposed)
GET /api/medications; POST /api/prescriptions; GET /api/staff/tasks?type=APPROVAL|PACKAGING|DELIVERY; POST /api/prescriptions/{id}/approve|reject|start-packaging|complete-packaging|call|deliver (separate endpoints); GET /api/tracking/{token}; GET /api/tracking/{token}/events (SSE); GET /api/waiting-room (called tickets only). Creation requires Idempotency-Key and returns ticket and token; replays return the original HTTP result. Staff task DTO includes medication details. Patient DTO contains ticket, status, version and updatedAt only. Return 404 for unknown IDs/tokens, 400 invalid input, 409 invalid transition. Avoid logging private URLs and set no-store/referrer policy for tracking.

SSE: single backend instance; emit committed state changes only. Register stream then read current committed state, serialize/version updates and ignore older versions on client. Reconnect fetches snapshot; periodic authoritative snapshot/reconciliation repairs missed in-memory notifications (including commit-before-notification failure). Use heartbeat, cleanup on disconnect and fallback polling if unavailable. Public waiting-room can use simple polling. Staff can refresh/poll lists. No need for durable SSE events in this MVP.

## Tests
Use Kotest (FunSpec, Kotest assertions, optional property tests) for all backend tests. Use MockK sparingly and compatible Kotest Spring integration where required. Manage Testcontainers lifecycle via Kotest hooks/extensions; do not use JUnit Jupiter or its Testcontainers extension. Gradle `useJUnitPlatform()` is the test execution infrastructure, not a choice of JUnit Jupiter as test framework. Check that Gradle discovers and executes Kotest specs.

Unit: pure Kotlin domain and application tests without Spring or a database; DTO/entity mapping tests where useful; valid/invalid transitions, positive quantities. Verify core imports are framework-independent and adapters do not bypass application ports. PostgreSQL integration: multi-item rollback, concurrent oversell, rejection twice, transactional rollback of state/history/outbox. RabbitMQ integration: actual queue routing, broker outage with pending event then recovery, unroutable publish must remain pending, duplicate event produces one task, consumer exception rolls back dedup and task, redelivery after commit is safe. Test relay confirm-before-mark failure by injecting failure after positive confirm. Additional PostgreSQL integration: concurrent same-key HTTP submissions, equivalent reordered payload, changed payload 409, rollback/retry, replay after restart with unchanged stock/outbox counts. Concurrent duplicate broker deliveries must produce one task. Full smoke flow from creation to delivery, and patient updates/reconnect. Prefer Testcontainers with actual PostgreSQL/RabbitMQ; record tests not executed and prerequisites. Do not replace broker tests with mock-only assertions.

## Trade-offs
Single instance SSE, demo unauthenticated staff UI, no clinical validation, no personal data, no production deployment guarantees. Outbox adds eventual task availability; UI should handle brief delay and show errors accurately. Polling publisher simpler than CDC for this timebox. Keep operational visibility and document manual DLQ recovery. No claims of regulatory compliance.

## Implementation stack and mapping contracts (V7)

| Concern | Decision |
|---|---|
| Language / runtime | Kotlin/JVM, Java 21 LTS |
| Framework | Spring Boot 4.x stable |
| Build | Gradle Kotlin DSL, Gradle Wrapper, JVM toolchain 21 |
| Deployment | One modular monolith, hexagonal architecture |
| HTTP representation | Immutable Kotlin data class DTOs |
| Mapping | MapStruct, compile-time generation via Kotlin kapt |
| Persistence API / provider | Jakarta Persistence / Hibernate ORM, Boot-managed |
| Database connectivity | PostgreSQL JDBC driver |
| Schema | Flyway versioned migrations; Hibernate `ddl-auto=validate` |

A modular monolith avoids the deployment, network and coordination overhead of microservices within a small project and the 2–5 hour timebox. Keep module boundaries explicit without introducing redundant build modules.

DTOs belong exclusively to inbound web adapters. Use immutable Kotlin data classes and validate request data at the HTTP boundary. Domain models remain pure Kotlin. Persistence entities are regular classes with JPA-compatible constructors and openness where required; configure Kotlin JPA compiler support appropriately.

Mapping direction: HTTP DTO -> application command -> domain operation; application result -> HTTP response DTO; domain model <-> persistence entity. MapStruct is used for structural conversions in inbound/outbound adapters, never in the core. Configure the `org.mapstruct:mapstruct` dependency and `mapstruct-processor` through kapt; select compatible stable versions. Use Spring component-model mappers where useful, constructor injection, and explicit unmapped-target policy ERROR. Explicitly exclude server-owned fields from inbound mappings. Reconstitute domain models using validated constructors/factories and preserve identity, version, status and invariants. Do not use generic direct DTO-to-entity mapping to bypass application use cases. Test generated mapping, enum/null handling and DTO JSON round-trips with Kotest. If annotation processing is incompatible, report the blocker and obtain approval before changing the contract.

Use Spring Boot dependency management for Hibernate ORM and related Jakarta APIs; Hibernate is the JPA provider, not the JDBC driver. Flyway owns all schema DDL and seed migrations, and Hibernate only validates the migrated schema. Maintain the existing SQL portability exceptions, transactional outbox/inbox, API idempotency, pessimistic locking and transaction boundaries. The mapping mechanism must not change these guarantees.

Reference documentation: https://kotlinlang.org/docs/kapt.html ; https://docs.spring.io/spring-boot/4.0/reference/features/kotlin.html . Select dependency versions and verify compilation in Phase 01; execute automated compatibility and mapping tests in Phase 05.

## Environment strategy (V8)
See `ENVIRONMENTS.md` for the configuration contract. Use Spring Boot local/test/prod profiles with common defaults, separate schema and demo data migrations, real Testcontainers, version-aligned infrastructure and a single application artifact. No new runtime service, staging deployment or additional database engine is required.

## Implementation execution policy

Follow `MASTER_IMPLEMENTATION_PROMPT.md` and `IMPLEMENTATION_STATUS.md`. During Phases 01–04, do not execute automated tests or Gradle tasks that implicitly execute them. Execute the full Kotest and Testcontainers suite in Phase 05 after backend and frontend implementation. Use immutable Kotlin data classes for transport contracts; Java Records and Kotlin `@JvmRecord` are excluded.
