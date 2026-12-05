# Environment management and testing isolation

## Profiles
| Concern | local | test | prod |
|---|---|---|---|
| PostgreSQL / RabbitMQ | Docker Compose | Kotest-managed Testcontainers | External endpoints |
| Flyway | Schema + demo seed | Schema + test fixtures | Schema only |
| Hibernate | validate | validate | validate |
| Outbox scheduler | Enabled | Explicitly controlled | Enabled |
| Logging | INFO, optional targeted DEBUG | INFO | INFO |
| Credentials | Safe local-only defaults | Container-generated | External secrets |

## Configuration
Use application.yml for shared settings, application-local.yml and application-prod.yml in main resources, and application-test.yml in test resources. Activate profiles explicitly. Configure production endpoints and credentials via environment variables, with no insecure production fallbacks. Commit .env.example, never .env or real credentials. Do not log tracking tokens, idempotency keys or sensitive bodies, even in local debug mode. Use health checks and readiness-aware startup.

Flyway owns all schema DDL. Keep schema migrations in db/migration and local demo seeds in a separate location (distinct migration versions); include seed location only in local profile. Test fixtures must be isolated and repeatable. Production requires independently provisioned inventory; no demo seed. Hibernate validates only; disable Open Session in View. Use the same pinned PostgreSQL and RabbitMQ image versions locally and in tests where practical.

## Testing
Automated test execution is deferred until Phase 05, after backend and frontend implementation. Compilation, migration validation, infrastructure startup and health checks are permitted in Phases 01–04.

Pure Kotlin domain and use case tests require no Spring or Docker. Use Kotest FunSpec and assertions, MockK only where needed. Integration tests use real PostgreSQL and RabbitMQ with containers managed by Kotest hooks/extensions; no JUnit Jupiter or H2. Gradle useJUnitPlatform() is allowed for Kotest execution. Inject dynamic connection settings and use real Flyway migrations. Make relay scheduling configurable and support explicit invocation in tests. Use bounded polling/condition waits for asynchronous operations. Test rollback, concurrent reservations and HTTP keys, duplicate events, broker outage/recovery, unroutable events, confirm-before-mark failure, commit-before-ACK redelivery, and SSE reconnection. Run an end-to-end smoke flow using Compose.

## Delivery
Build the same artifact for local and prod runtime profiles. Provide Gradle wrapper, Dockerfiles, compose.yaml, .env.example and a README. Document startup, test commands, ports, configuration and limitations. Production profile support is not a claim of production readiness; staff authentication and production deployment are out of scope. No staging, Kubernetes, Terraform or complex CI required.
