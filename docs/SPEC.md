# Pharmacy Flow — Behavioral specification

Read `../INTENT.md`, `REQUIREMENTS.md` and `ARCHITECTURE.md` together with this document. This file defines observable behavior and acceptance scenarios, not a second technical design. Requirement identifiers refer to REQUIREMENTS.md.

## Implementation baseline
The backend is a single deployable Kotlin/Spring Boot 4 modular monolith targeting Java 21. This is a technical acceptance constraint; runtime and build configuration are defined in ARCHITECTURE.md. All existing behavioral scenarios remain unchanged.

## Interface contract
Controllers expose REST over HTTP using immutable JSON request and response DTOs, with the status codes specified below. Map requests to transport-independent application commands and results back to response DTOs. Do not expose persistence entities, ORM internals or lazy-loaded objects in HTTP responses. The tracking SSE endpoint uses HTTP event streaming and remains subject to the same privacy and versioning rules. Technical layer boundaries and SQL portability rules are defined in ARCHITECTURE.md.

## 1. Prescription creation (R1, R2, R3, R11)
- Staff selects one or more known medications with positive integer quantities. Reject duplicate medication lines, unknown medications, invalid quantities and missing/malformed UUID Idempotency-Key with HTTP 400; do not mutate inventory.
- With sufficient stock, atomically create prescription, reserve all items, record history, persist an outbox event and store the original HTTP response. Return HTTP 201 with ticket and private tracking token after commit. Status is PENDING_APPROVAL; an approval task becomes available asynchronously.
- If any item has insufficient stock, persist an OUT_OF_STOCK prescription and original response (HTTP 201, with status indicating the business outcome); do not reserve any item or create an approval event/task. The patient is directed to speak to a pharmacist.
- Replay the original response for the same key and equivalent valid request, including reordered medication lines. A changed valid request with the same key returns HTTP 409. Concurrent submissions with the same key produce one prescription. Unexpected failure rolls back the idempotency claim and all business changes.
- The frontend retains its key for retries after timeout and generates a new key only for a deliberate new submission. Never show a second ticket for a replay.

## 2. State and task contract (R3–R6)
| Command | Required state | Required open task | Result | Task effect |
|---|---|---|---|---|
| Approve | PENDING_APPROVAL | APPROVAL | APPROVED | Complete approval; route packaging |
| Reject | PENDING_APPROVAL | APPROVAL | REJECTED | Complete approval; release stock atomically |
| Start packaging | APPROVED | PACKAGING | PACKAGING | Keep packaging open |
| Complete packaging | PACKAGING | PACKAGING | READY_FOR_PICKUP | Complete packaging; route delivery |
| Call | READY_FOR_PICKUP | DELIVERY | CALLED | Keep delivery open |
| Deliver | CALLED | DELIVERY | DELIVERED | Complete delivery |

Unknown prescription returns 404; wrong state or missing required task returns 409. Successful commands may return 200 with current status. Repeated commands must not repeat stock or task effects. Terminal states are REJECTED, OUT_OF_STOCK and DELIVERED. No further transitions are allowed. RECEIVED is an internal initial state. Every committed transition records history. Stock was already decremented on reservation; delivery does not decrement it again.

## 3. Patient tracking (R7, R8)
| State | Patient-facing message / next action |
|---|---|
| RECEIVED | Prescription received; please wait |
| PENDING_APPROVAL | Awaiting pharmacist review |
| APPROVED | Awaiting preparation |
| PACKAGING | Your medication is being prepared |
| READY_FOR_PICKUP | Ready; please wait for your number to be called |
| CALLED | Please proceed to the counter |
| DELIVERED | Medication collected |
| REJECTED / OUT_OF_STOCK | Please speak to a pharmacist |

The private tracking view includes the ticket, current step, plain-language instruction and connection status. Initial load and reconnect recover authoritative committed state. Older updates cannot overwrite newer ones. A disconnect must not be presented as live. No invented ETAs, misleading percentages or public medication data. Use accessible text, keyboard navigation and live announcements. Unknown token returns 404. Waiting-room view lists only CALLED tickets; delivered tickets disappear after refresh/poll. Staff can share the private link; QR is optional.

## 4. Acceptance scenarios (R1–R11)
Use Kotest for backend specifications and real PostgreSQL/RabbitMQ integration tests via Testcontainers as described in ARCHITECTURE.md.

| ID | Given / When | Then |
|---|---|---|
| S01 | Valid prescription, enough stock; submit | One ticket, atomic reservation, pending approval, routed approval task |
| S02 | Multi-item request; one item lacks stock | No stock changes, OUT_OF_STOCK, no approval task |
| S03 | Stock 10; independent concurrent requests for 8 and 7 | Only one reserves; remaining stock is nonnegative |
| S04 | Open approval; reject twice | Stock restored once, terminal state, repeated action conflicts |
| S05 | Valid approval; package, call, deliver | Ordered lifecycle, one task per stage, no second stock decrement |
| S06 | Attempt delivery before call or approval without task | Conflict, no state/history/stock changes |
| S07 | Same key, same request (including reordered lines), concurrently or after restart | Original response, one reservation and one routed event |
| S08 | Same key, different valid request | Conflict; original result unchanged |
| S09 | Failure before creation transaction commits; retry | No partial state or claimed key survives; retry succeeds |
| S10 | Broker unavailable after business commit; then recovers | Pending outbox remains and is eventually routed after recovery |
| S11 | Publish unroutable or unconfirmed | Outbox not marked published; retry recorded |
| S12 | Confirm succeeds but relay fails before marking published | Retry may duplicate delivery; only one task exists |
| S13 | Concurrent duplicate broker messages | One consumer business effect; ACK after commit |
| S14 | Consumer fails after inbox insert before commit; redelivery | Inbox/task rolled back; retry processes successfully |
| S15 | Patient disconnects while state changes; reconnects | Latest committed state visible, older updates ignored |
| S16 | Packaging completes, then pharmacist calls, then delivers | Public display shows ticket only while CALLED |
| S17 | Fresh checkout and documented startup command | App runs and complete demo flow is possible |

## 5. Error and privacy contract
Return clear user-safe errors; do not expose stack traces, private tokens, request bodies or clinical details in logs. Tracking responses are no-store. Demo staff endpoints are unauthenticated and must be documented as such. API paths, event schemas, retry policy and transactional implementation are owned by ARCHITECTURE.md.

## 6. Completion
Required scenarios must be implemented and their test execution reported honestly. If the timebox prevents a scenario from being tested, document the gap; do not claim success. Optional features must not block the core journey.

## Representation and build acceptance

REST JSON request and response contracts use immutable Kotlin data classes. The JSON field names, status codes and existing acceptance scenarios remain unchanged. Controllers map DTOs to application commands and results back to DTOs; persistence adapters map domain models to regular JPA entities and reconstruct domain models through valid constructors/factories. MapStruct generates structural mappings at compile time. No HTTP DTO or JPA entity crosses into the domain. Test mapping and JSON serialization/deserialization using Kotest. A clean Java 21 compilation must generate the mappers; execute tests in Phase 05. Flyway initializes PostgreSQL before Hibernate validates the schema. Use Spring Boot 4 and its managed Hibernate provider.

## Environment behavior (V8)
The local profile loads demo inventory; test profile uses independent fixtures; prod profile does not seed demonstration data. All profiles use the same schema migrations and Hibernate schema validation. During a broker outage the committed outbox remains pending; deterministic integration tests may invoke the relay directly with its scheduler disabled. Patient tracking and staff workflow semantics are identical across profiles.
