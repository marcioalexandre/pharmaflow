# Pharmacy Flow — Agent instructions

## Goal and scope
Build a working pharmacy prescription-to-patient workflow in a 2–5 hour challenge. Patient experience comes first. Read `INTENT.md`, `KICKOFF.md`, `docs/REQUIREMENTS.md`, `docs/SPEC.md`, `docs/ARCHITECTURE.md`, `docs/ENVIRONMENTS.md`, and `docs/MASTER_IMPLEMENTATION_PROMPT.md` in full before changing code. Intent defines priorities, requirements define scope, specification defines observable behavior, and architecture defines technical contracts. Raise contradictions explicitly before implementation. Use English for code, UI, documentation and commits. Prefer simple, maintainable solutions over extra features.

## Technical constraints
- Document every Kotlin class, interface and data class with KDoc explaining its purpose and functionality. Keep the documentation in English and update it when behavior changes.
- Format all Kotlin code according to the standard ktlint rules. Prefer `cd backend && ./gradlew ktlintFormat` over manual whitespace-only edits, and run `cd backend && ./gradlew ktlintCheck` before completing Kotlin changes. Avoid file-level suppressions and custom rule exceptions unless a concrete conflict requires one and is documented.
- Use ESLint for frontend linting. Keep an ESLint configuration and `lint` package script available, run `cd frontend && npm run lint` after frontend changes, fix relevant findings, and report the command and result. If the project does not yet have ESLint configured, add the minimal compatible configuration and script as part of the frontend work before claiming lint verification.
- Test every controller endpoint and service-layer function for both its happy path and relevant exception handling, using mocks for collaborators where appropriate. Controller slice tests or other suitable tests are acceptable; use Kotest and MockK for mocks.
- Centralize controller exception handling in `@ControllerAdvice` classes with `@ExceptionHandler` methods, mapping exceptions to explicit, user-safe HTTP responses.
- Kotlin/JVM on Java 21 (JDK 21), Spring Boot 4, Gradle Kotlin DSL, PostgreSQL, Flyway, RabbitMQ, React/TypeScript, Tailwind, SSE, Docker Compose. Use compatible stable versions and commit lockfiles and Gradle wrapper.
- Single deployable Spring Boot 4 modular monolith, organized by business feature. Set Gradle Kotlin JVM toolchain and bytecode target to 21; use Java 21 for build, tests and runtime containers. Verify versions and document prerequisites. No microservices, Kubernetes, external auth or paid dependencies.
- PostgreSQL is the source of truth. RabbitMQ must actually route workflow tasks. No Redis or application cache in the MVP; never use cache as authoritative deduplication or stock state.
- Never dual-write PostgreSQL and RabbitMQ in a business transaction. Persist business changes, history and outbox records atomically. Only the outbox relay publishes workflow events. Use publisher confirms AND mandatory returns; do not mark unroutable, negatively acknowledged or timed-out messages as published.
- Consumers use a transactional inbox (processed_messages) for deduplication by (consumer_name,event_id), unique task constraints and acknowledge only after commit. Never claim exactly-once delivery.
- Require Idempotency-Key on POST /api/prescriptions. Atomically claim the key, check canonical request hash, create prescription/reserve stock/write outbox and persist the original HTTP result. Replay identical requests; return 409 for conflicting payloads. Use PostgreSQL uniqueness and ON CONFLICT, not check-then-insert. See architecture for privacy and scope.
- Validate state transitions and quantities; lock inventory rows in deterministic order; prevent negative stock and double release/delivery. Use a single database transaction for multi-item reservation.
- Keep patient tokens unguessable and private. Public displays show ticket numbers only. Never log tokens or sensitive medication details. Demo staff endpoints are unauthenticated; document that this is not production-ready.
- SSE is best-effort notification, not durable delivery. Read authoritative state on connection/reconnection; ensure missed updates are repaired. Do not send sensitive data in public feeds.

- Use Kotest as the exclusive JVM test framework, with FunSpec and Kotest assertions. Use MockK only where needed. Use Testcontainers with real PostgreSQL and RabbitMQ and Kotest-managed lifecycle (no JUnit Jupiter annotations, assertions, engine or Testcontainers JUnit extension). Gradle useJUnitPlatform() is allowed as the Kotest runner infrastructure. Select compatible Kotest/Spring integration versions. Exclude JUnit Jupiter and Mockito dependencies from Spring Boot 4 test starter if used.

## Hexagonal architecture and persistence rules
- Apply Ports and Adapters within the modular monolith. Core dependencies point inward; keep domain pure Kotlin and application ports/use cases independent of HTTP, JPA/Hibernate and AMQP.
- REST over HTTP is mandatory for controller endpoints, with immutable JSON request/response DTOs, explicit mapping and HTTP status/error handling. SSE remains the tracking stream. Controllers and message listeners call use cases, never Spring Data repositories directly.
- Separate controller DTOs, application commands/results, domain models and persistence entities. No JPA annotations or entities in domain/application; no transport DTOs in domain. Keep ORM, Spring Data, EntityManager and lazy loading in persistence adapters. Use MapStruct-generated mappers and core-owned repository ports.
- Coordinate transactions through a core-owned transaction boundary port or transactional infrastructure decorator; preserve one datasource/transaction manager for atomic outbox, inbox, idempotency and stock operations. ACK after commit.
- Prefer standard JPA/JPQL and ANSI/ISO SQL where feasible. PostgreSQL-specific SQL is permitted when needed for atomicity, locking or existing schema features, isolated in persistence adapters/migrations and documented. Never sacrifice correctness for portability. Do not add a second database implementation.
- Prefer ANSI/ISO SQL in database migrations to reduce coupling to a particular database. Document PostgreSQL-specific migration features when they are needed for correctness or the specified schema.
- Use Flyway and schema validation; disable Open Session in View. Keep package structure pragmatic for the 2–5 hour timebox. Test domain and use cases without infrastructure using Kotest; test actual persistence/transaction behavior with Testcontainers.

## Working method
1. Inspect existing files and tooling; preserve user changes. Before implementing, report the intended scope, files and risks for the current phase.
2. Implement the six phases sequentially; proceed automatically when implementation acceptance criteria are met. Do not silently expand scope or change architecture. Document deviations and maintain `docs/IMPLEMENTATION_STATUS.md`.
3. Run relevant builds/tests; report exact commands, outcomes and remaining failures. Do not claim tests passed unless executed. Never weaken assertions to hide bugs.
4. Keep secrets out of Git; use local demo configuration. Do not deploy, push or perform destructive Git operations without permission.
5. Prefer a runnable vertical slice. If time is short, simplify styling or optional features, not stock consistency or message reliability.

## Phases
1. Project initialization.
2. Domain, persistence and HTTP idempotency.
3. Transactional outbox, inbox and RabbitMQ.
4. Patient and staff interfaces.
5. Integration and resilience testing.
6. Documentation and final review.

Follow the phase-specific objectives and acceptance criteria in `docs/MASTER_IMPLEMENTATION_PROMPT.md` and record progress in `docs/IMPLEMENTATION_STATUS.md`. Automated tests must not be executed during phases 01–04; inspect task dependencies before running build tasks. Compile, validate migrations, start infrastructure and perform health checks as appropriate. Execute automated tests during phase 05 after the complete backend and frontend are implemented. Phase 06 regression tests run only when changes require them. Previously executed tests remain historical facts, not evidence for later changes.

Definition of done: complete prescription-to-patient flow, tested stock invariants and outbox failure recovery, reproducible startup with `docker compose up --build`, and honest documentation.

## README and architecture diagrams
- Create and maintain a root `README.md` with complete, verified instructions for running the backend and frontend, both with Docker Compose and independently where supported. Include prerequisites, configuration and profiles, dependencies, exact commands, ports, test commands, troubleshooting and known limitations. Keep instructions aligned with the current implementation and identify features that are not yet implemented.
- Use Mermaid in the documentation for a sequence diagram of the prescription-to-patient workflow and C4 models covering the system context and container architecture. Include a component-level C4 diagram when it helps explain the modular monolith. Clearly label planned behavior and update the diagrams as implementation changes; do not present future functionality as already working.

## Mandatory implementation stack (V7)

- Use Kotlin/JVM with Java 21 LTS for compilation, tests and runtime; Kotlin remains mandatory in the challenge. Use Spring Boot 4.x stable and Gradle Kotlin DSL with a committed Gradle Wrapper. Validate the selected versions together before implementing.
- Use immutable Kotlin data classes for REST and messaging DTOs, separate from domain models and JPA entities. Do not use Java Records or Kotlin @JvmRecord; protect collections from unintended mutation.
- Use MapStruct (via Kotlin kapt) for compile-time mapping between transport DTOs, application commands/results, domain models and persistence entities, within adapters only. Explicitly handle semantic conversions, domain factories and invariants; do not generate mappings that bypass them. Fail compilation on unintended unmapped target properties; explicitly ignore deliberate omissions. Verify generated mappings with Kotest.
- Hibernate ORM is the Jakarta Persistence (JPA) provider; the PostgreSQL JDBC driver is the database driver. Use Boot-managed Hibernate versions and isolate ORM behind persistence ports. Flyway alone creates and evolves the schema; Hibernate validates it (`ddl-auto=validate`).
- Prefer a single deployable modular monolith with hexagonal boundaries to avoid unnecessary complexity within the 2–5 hour challenge. Do not introduce separate Gradle modules or services merely to mirror layers.

## Environment and startup requirements (V8)
- Read `docs/ENVIRONMENTS.md` before implementing. Support local, test and prod profiles; local Compose is the runnable demonstration, not a production deployment.
- Use real PostgreSQL and RabbitMQ with Kotest-managed Testcontainers; no H2, no dependence on manually running services. Disable or explicitly control scheduled relay execution for deterministic tests; use bounded condition waits, not arbitrary sleeps.
- Keep secrets out of Git; provide `.env.example`, safe local-only defaults, and fail fast for missing required production settings. Use the same build artifact across runtime profiles.
- Phase 01 includes DTO/MapStruct compilation, Flyway/Hibernate validation and Compose startup checks. Defer execution of mapping, Kotest discovery and automated compatibility tests until phase 05.
- Before each phase, report a concise plan and proceed without routine approval; stop only for the material blockers identified in the master prompt.
