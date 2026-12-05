# Pharmacy Flow

See the [implementation roadmap](docs/ROADMAP.md) for phase tracking.

The end-to-end implementation is in progress. The backend, patient tracking and staff interfaces have not yet been verified as a complete workflow; messaging reliability and stock concurrency are unverified. Demo staff access will be unauthenticated and is not production-ready. Use synthetic data only.

See [frontend design and tracking behavior](docs/FRONTEND_DESIGN.md) for the patient-first visual system, backend status mapping, accessibility, and live-update behavior.

![Staff interface captured from the local demo](docs/images/staff.png)

### Patient order tracking

![Patient order tracking page showing a live ticket and pharmacist approval status](docs/images/patient-tracking.png)

### Patient waiting room

The waiting-room display shows called ticket numbers only. This screenshot captures the empty state because no tickets had been called when it was taken.

![Patient waiting-room screen captured from the local demo](docs/images/patient-waiting-room.png)

## Prerequisites and startup

Install Docker with Compose. For local builds use JDK 21 and Node 20 or later. Run `docker compose up --build`; the frontend is at http://localhost:3000 and backend health at http://localhost:8080/actuator/health. PostgreSQL and RabbitMQ credentials default to local-only demo values; `.env.example` shows overrides. Existing PostgreSQL volumes retain their initialized credentials and data.

Run backend tests with `cd backend && ./gradlew test` (Windows: `gradlew.bat test`). Run the frontend lint and production build with `cd frontend && npm ci && npm run lint && npm run build`.

Format backend Kotlin with `cd backend && ./gradlew ktlintFormat`; verify style with `cd backend && ./gradlew ktlintCheck`. The standard Gradle `check` lifecycle includes ktlint validation. Formatting does not execute automated tests.

The `local` profile applies the schema and demo inventory; `test` uses schema-only migrations and isolated fixtures; `prod` requires external database and broker configuration through `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`, `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USER`, and `RABBITMQ_PASSWORD`, and excludes demo inventory. The same backend artifact runs each profile. Production deployment and authentication are out of scope.

PostgreSQL-specific schema features include UUID, TIMESTAMPTZ, JSONB, sequence defaults and a partial outbox index. PostgreSQL is the only supported database. Creation stores idempotency results, stock changes and outbox records transactionally. The outbox relay, inbox consumers and workflow routing are implemented but concurrency and failure scenarios remain unverified.

## Selected stack

The scaffold pins Spring Boot 4.0.0, Kotlin 2.2.21, Gradle 9.3.0, MapStruct 1.6.3, Kotest 6.0.5 and Testcontainers 1.21.3; Spring Boot manages Hibernate and Flyway versions. The frontend uses React 19.2, TypeScript 5.9, Tailwind 4.1 and Vite 6.4.6. Compose and integration tests use PostgreSQL 17.6 and RabbitMQ 4.1.4. The integration smoke test validates the mapped medication entity and schema, not yet every future persistence entity.

## Independent development

Use Docker Compose for the infrastructure, then run each application in a separate terminal. Stop any running Compose backend and frontend first if their ports are already in use; the following command starts only the dependencies:

```sh
docker compose up -d postgres rabbitmq
```

PostgreSQL and RabbitMQ are exposed on loopback ports 5432 and 5672. With the local defaults from `.env.example`, start the backend with:

```sh
cd backend
SPRING_PROFILES_ACTIVE=local ./gradlew bootRun
```

For Windows, set `SPRING_PROFILES_ACTIVE` to `local` in your shell and run `gradlew.bat bootRun`. If you change the Compose credentials, set `DATABASE_USER`, `DATABASE_PASSWORD`, `RABBITMQ_USER`, and `RABBITMQ_PASSWORD` to the same values for the backend. Run the frontend separately:

```sh
cd frontend
npm ci
npm run lint
npm run dev
```

Vite prints its local URL (normally http://localhost:5173). The development server proxies API requests to the backend on port 8080. Use `docker compose ps` and `docker compose logs backend` to investigate startup failures; ensure ports 3000, 8080, 5432 and 5672 are free as applicable. `docker compose down` stops the demo while retaining its database volume. Integration tests need a working Docker daemon and start isolated containers.

## Architecture diagrams

The following C4-style views show the implemented deployment and intended workflow. End-to-end behavior remains unverified.

```mermaid
C4Context
    title Pharmacy Flow system context
    Person(patient, "Patient", "Tracks a prescription privately")
    Person(staff, "Pharmacy staff", "Coordinates review, preparation and handover")
    System(pharmacy, "Pharmacy Flow", "Prescription-to-patient workflow")
    Rel(patient, pharmacy, "Views prescription progress")
    Rel(staff, pharmacy, "Creates and processes prescriptions")
```

```mermaid
C4Container
    title Pharmacy Flow containers
    Person(patient, "Patient")
    Person(staff, "Pharmacy staff")
    System_Boundary(system, "Pharmacy Flow") {
        Container(ui, "Frontend", "React, TypeScript", "Patient and staff interfaces")
        Container(api, "Backend", "Kotlin, Spring Boot", "Modular monolith, REST and SSE")
        ContainerDb(db, "Database", "PostgreSQL", "Authoritative workflow state")
        ContainerQueue(broker, "Broker", "RabbitMQ", "Routes workflow events")
    }
    Rel(patient, ui, "Uses")
    Rel(staff, ui, "Uses")
    Rel(ui, api, "HTTP and SSE")
    Rel(api, db, "Transactions")
    Rel(api, broker, "Publishes and consumes events")
```

The sequence below describes the intended happy path; the complete sequence remains unverified. Publication is asynchronous and may be retried; task creation is deduplicated transactionally.

```mermaid
sequenceDiagram
    actor Staff
    actor Patient
    participant UI as Frontend
    participant API as Backend use cases
    participant DB as PostgreSQL
    participant Relay as Outbox relay
    participant MQ as RabbitMQ
    Staff->>UI: Submit prescription
    UI->>API: Create with idempotency key
    API->>DB: Atomically reserve stock and write prescription, history and outbox
    API-->>UI: Ticket and private tracking link
    Relay->>DB: Select pending event
    Relay->>MQ: Publish with confirms and mandatory routing
    MQ->>API: Deliver workflow event
    API->>DB: Atomically deduplicate and create task
    Staff->>API: Review, prepare, call and deliver
    API->>DB: Commit each valid transition
    Patient->>UI: Open private tracking link
    UI->>API: Read current state and subscribe to SSE
    API-->>UI: Committed updates; reconnect reads current state
```

Publisher confirms, mandatory returns, the outbox relay, inbox consumers, retries and dead-letter routing are implemented; their reliability is not yet verified.

REST DTOs use immutable Kotlin data classes.

The prescription creation adapter uses PostgreSQL-specific SQL for the atomic idempotency claim, sequence-backed ticket allocation and JSONB outbox and response storage. Prescription, item and history persistence uses JPA; inventory uses JPA pessimistic locks. Task-gated transition use cases and staff endpoints are implemented but have not yet been verified by the deferred automated suite.

## Messaging operations (implementation in progress)

The outbox relay retries unpublished events with a capped delay and keeps their stable event IDs. Inspect pending events with `docker compose exec postgres psql -U pharmacy -d pharmacy -c "SELECT event_id, event_type, attempts, next_attempt_at, last_error FROM outbox_events WHERE published_at IS NULL ORDER BY created_at"`. Inspect the `pharmacy.approval.dlq`, `pharmacy.packaging.dlq`, and `pharmacy.delivery.dlq` queues using RabbitMQ management tools. After investigating and correcting the cause, replay the original message to its original exchange and routing key while preserving the original event ID and message ID; duplicates are expected and handled by the inbox. This recovery procedure and the relay's failure guarantees have not yet been tested.

Additional diagrams for the hexagonal boundary, state machine, outbox, inbox and database relationships are in [docs/ARCHITECTURE_DIAGRAMS.md](docs/ARCHITECTURE_DIAGRAMS.md). Current test results and unverified scenarios are in [docs/VERIFICATION.md](docs/VERIFICATION.md).

## API overview

All staff endpoints are unauthenticated in this demonstration. Errors use user-safe Problem Detail responses. Creation requires a random UUID `Idempotency-Key`; an identical retry replays the original HTTP 201 response, and a different valid body with the same key returns HTTP 409. The response includes a private tracking token: protect it as a secret.

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/medications` | Staff medication catalog |
| POST | `/api/prescriptions` | Create or replay a prescription |
| GET | `/api/prescriptions/{id}` | Staff prescription detail |
| GET | `/api/staff/tasks?type=APPROVAL\|PACKAGING\|DELIVERY` | Open staff tasks |
| POST | `/api/prescriptions/{id}/approve`, `/reject` | Review actions |
| POST | `/api/prescriptions/{id}/start-packaging`, `/complete-packaging` | Preparation actions |
| POST | `/api/prescriptions/{id}/call`, `/deliver` | Collection actions |
| GET | `/api/tracking/{token}` | Patient-safe current snapshot; `no-store` |
| GET | `/api/tracking/{token}/events` | SSE snapshots with version and periodic reconciliation |
| GET | `/api/waiting-room` | Called ticket numbers only |

Unknown prescriptions or tracking tokens return 404, malformed requests return 400, and invalid transitions or idempotency conflicts return 409. SSE is a best-effort, single-instance stream; the client reconnects and reloads authoritative state, with periodic reconciliation to repair missed updates.

See [docs/DEMO.md](docs/DEMO.md) for the demonstration sequence. RabbitMQ's management interface is present inside the container but is not exposed to the host by the default Compose configuration. Local demo credentials are not production credentials.

## Architectural rationale and limitations

The modular monolith keeps deployment and local transactions simple. Application services depend on pure Kotlin domain rules and ports; adapters isolate HTTP, persistence and messaging. Kotlin on Java 21 supplies the application runtime, and immutable Kotlin data classes define transport contracts. Hibernate provides JPA, Flyway owns the schema, and MapStruct generates structural mappings. Standard JPA is used where practical; PostgreSQL-specific claims, sequence allocation, JSONB and relay locking are isolated in persistence adapters and documented migrations.

Business changes and outbox records share a database transaction to avoid PostgreSQL/RabbitMQ dual writes. Publisher confirms and mandatory returns guard publication; a crash after a confirm may cause a duplicate. The transactional inbox and unique task constraints make consumers idempotent under at-least-once delivery. PostgreSQL key claims and ordered inventory locks protect retries and stock decisions. Redis and application-level caching are omitted because they add infrastructure without supplying those transactional guarantees. The local, test and prod profiles share one artifact; prod credentials and addresses must be supplied externally and prod excludes demo inventory.

This is a demo, not production-ready: staff authentication and authorization, clinical validation, formal privacy and security review, production monitoring, backup and recovery procedures remain outstanding. The SSE subscriber is single-instance. Test coverage and scenarios not yet verified are listed in [docs/VERIFICATION.md](docs/VERIFICATION.md).

## Project structure

```text
backend/                     Kotlin application, Gradle wrapper, migrations and Kotest specs
  src/main/kotlin/
    prescription/domain/      Pure Kotlin prescription domain
    prescription/application/usecase/  Application use cases and contracts
    prescription/adapter/inbound/web/  HTTP controllers only
      dto/                    Immutable HTTP request/response data classes
      mapper/                 MapStruct HTTP mappings
      advice/                 Centralized HTTP error handlers
    prescription/adapter/outbound/persistence/  PostgreSQL adapters
    infrastructure/config/    Spring bean wiring
    infrastructure/messaging/ RabbitMQ topology and configuration
    infrastructure/persistence/entity/  JPA entities
  src/main/resources/        Profiles and Flyway schema/local seed migrations
  src/test/                  Kotest and Testcontainers specifications
frontend/                    React/TypeScript application and Nginx proxy
compose.yaml                 Local application, PostgreSQL and RabbitMQ
.env.example                 Local-only configuration example
docs/                        Specification, roadmap, status, verification and demo guide
```

See [Architecture](docs/ARCHITECTURE.md) for the package responsibilities and [architecture diagrams](docs/ARCHITECTURE_DIAGRAMS.md) for the system and use-case flows.
