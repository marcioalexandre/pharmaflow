# Pharmacy Flow

See the [implementation roadmap](docs/ROADMAP.md) for phase tracking.

The complete end-to-end workflow remains unverified. Several PostgreSQL/RabbitMQ integration scenarios, including inventory concurrency, idempotency, and outbox/inbox recovery, are marked VERIFIED in [docs/VERIFICATION.md](docs/VERIFICATION.md). The latest user-reported `WorkflowIntegrationTest` failed because the tracking snapshot returned 404; the controller was restored afterward, but that test has not yet been rerun. Staff access is unauthenticated and is not production-ready. Use synthetic data only.

See [frontend design and tracking behavior](docs/FRONTEND_DESIGN.md) for the patient-first visual system, backend status mapping, accessibility, and live-update behavior.

![Staff interface captured from the local demo](docs/images/staff.png)

### Patient order tracking

![Patient order tracking page showing a live ticket and pharmacist approval status](docs/images/patient-tracking.png)

### Local interview order lookup

On localhost, the Order Tracking entry also shows open tickets with ticket numbers and workflow statuses. Individual patient tracking still requires the private token or link.

![Local interview order lookup showing open ticket statuses](docs/images/order-tracking-demo.png)

### Patient waiting room

The waiting-room display shows called ticket numbers only. This screenshot captures the empty state because no tickets had been called when it was taken.

![Patient waiting-room screen captured from the local demo](docs/images/patient-waiting-room.png)

## Prerequisites and startup

Install Docker with Compose. For local builds use JDK 21 and Node.js 20.19+, 22.13+, or 24+. Run `docker compose up --build`; the frontend is at http://localhost:3000 and backend health at http://localhost:8080/actuator/health. PostgreSQL and RabbitMQ credentials default to local-only demo values; copy `.env.example` to `.env` to override them. Existing PostgreSQL volumes retain their initialized credentials and data.

Run backend tests with `cd backend && ./gradlew test` (Windows: `gradlew.bat test`). Run the frontend lint and production build with `cd frontend && npm ci && npm run lint && npm run build`.

Format backend Kotlin with `cd backend && ./gradlew ktlintFormat`; verify style with `cd backend && ./gradlew ktlintCheck`. The standard Gradle `check` lifecycle includes ktlint validation. Formatting does not execute automated tests.

The `local` profile applies the schema and demo inventory; `test` uses schema-only migrations and isolated fixtures; `prod` requires external database and broker configuration through `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`, `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USER`, and `RABBITMQ_PASSWORD`, and excludes demo inventory. The same backend artifact runs each profile. Production deployment and authentication are out of scope.

PostgreSQL-specific schema features include UUID, TIMESTAMPTZ, JSONB, sequence defaults and a partial outbox index. PostgreSQL is the only supported database. Creation stores idempotency results, stock changes and outbox records transactionally. The outbox relay, inbox consumers and workflow routing are implemented; some concurrency and failure scenarios are verified, while others remain open in the verification matrix.

## Selected stack

The project pins Spring Boot 4.0.0, Kotlin 2.2.21, Gradle 9.3.0, MapStruct 1.6.3, Kotest 6.0.5 and Testcontainers 1.21.3; Spring Boot manages Hibernate and Flyway versions. The frontend uses React 19.2, TypeScript 5.9, Tailwind 4.1, Vite 6.4.6 and ESLint 10.16. Compose and integration tests use PostgreSQL 17.6 and RabbitMQ 4.1.4. The mapping smoke spec verifies a generated sample DTO-to-command mapping and JSON round trip; the infrastructure smoke spec validates test-profile schema startup and RabbitMQ publisher configuration. They do not verify every application mapping or the complete workflow.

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

The following C4-style views show the implemented deployment and intended workflow. The full end-to-end behavior remains unverified; see the verification matrix for scenario-level results.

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
    API-->>UI: Committed updates reconnect reads current state
```

Publisher confirms, mandatory returns, the outbox relay, inbox consumers, retries and dead-letter routing are implemented. Several failure and recovery cases are verified, but the complete reliability matrix is not; see [docs/VERIFICATION.md](docs/VERIFICATION.md).

REST DTOs use immutable Kotlin data classes.

The prescription creation adapter uses PostgreSQL-specific SQL for the atomic idempotency claim, sequence-backed ticket allocation and JSONB outbox and response storage. Prescription, item and history persistence uses JPA; inventory uses JPA pessimistic locks. Several workflow transitions have integration coverage, but the latest full HTTP workflow run failed at patient tracking and awaits rerun after the controller fix.

## Messaging operations

The outbox relay retries unpublished events with a capped delay and keeps stable event IDs. Inspect pending events with `docker compose exec postgres psql -U pharmacy -d pharmacy -c "SELECT event_id, event_type, attempts, next_attempt_at, last_error FROM outbox_events WHERE published_at IS NULL ORDER BY created_at"` (replace the database username if `.env` overrides the local default). Inspect queue depths with `docker compose exec rabbitmq rabbitmqctl list_queues name messages_ready messages_unacknowledged`; the RabbitMQ management UI is not exposed on the host by default. Some relay, broker outage, DLQ and replay cases have been verified in isolated tests, but no operator-facing DLQ replay tool is included. Any manual replay tooling must preserve the original event ID and message ID; duplicate delivery is expected and handled by the inbox. See [docs/VERIFICATION.md](docs/VERIFICATION.md) for tested and untested cases.

Additional diagrams for the hexagonal boundary, state machine, outbox, inbox and database relationships are in [docs/ARCHITECTURE_DIAGRAMS.md](docs/ARCHITECTURE_DIAGRAMS.md). Current test results and unverified scenarios are in [docs/VERIFICATION.md](docs/VERIFICATION.md).

## API overview

All staff endpoints are unauthenticated in this demonstration. The `/track` entry page shows a local-only interview overview of open tickets using ticket number and status; this does not replace the private tracking token. Errors use user-safe Problem Detail responses. Creation requires a random UUID `Idempotency-Key`; an identical retry replays the original HTTP 201 response, and a different valid body with the same key returns HTTP 409. The response includes a private tracking token: protect it as a secret.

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
