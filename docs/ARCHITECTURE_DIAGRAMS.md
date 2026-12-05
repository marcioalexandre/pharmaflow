# Architecture diagrams

These diagrams describe the current single-instance MVP. Test coverage and limitations are tracked in [VERIFICATION.md](VERIFICATION.md).

## System context

```mermaid
C4Context
  title Pharmacy Flow context
  Person(patient, "Patient", "Tracks a prescription with a private link")
  Person(staff, "Pharmacy staff", "Registers, reviews, prepares and hands over prescriptions")
  System(pharmacy, "Pharmacy Flow", "Prescription workflow")
  Rel(patient, pharmacy, "Reads status and receives updates")
  Rel(staff, pharmacy, "Performs workflow actions")
```

## Hexagonal application

```mermaid
flowchart LR
  UI[React UI] --> WEB[REST and SSE adapters]
  MQ[RabbitMQ] --> LISTENER[Message listeners]
  WEB --> APP[Application services and ports]
  LISTENER --> HANDLER[Workflow event handler]
  APP --> DOMAIN[Pure Kotlin domain]
  APP --> STORE[Persistence adapters]
  HANDLER --> INBOX[Transactional inbox adapter]
  STORE --> PG[(PostgreSQL)]
  INBOX --> PG
  PG --> RELAY[Outbox relay]
  RELAY --> MQ
```

## Use case and database adapter flow

```mermaid
flowchart LR
  HTTP[HTTP Request<br/>POST /orders] --> Controller[OrderController<br/>Inbound adapter]
  Controller --> UseCase[CreateOrderUseCase<br/>Application / inbound port]
  UseCase --> Order[Order<br/>Domain entity]
  UseCase --> Port[OrderRepository<br/>Outbound port]
  Port -. implemented by .-> Adapter[PostgresOrderRepository<br/>Outbound adapter]
  Adapter --> PostgreSQL[(PostgreSQL)]
```

## Prescription state machine

```mermaid
stateDiagram-v2
  [*] --> RECEIVED
  RECEIVED --> PENDING_APPROVAL
  RECEIVED --> OUT_OF_STOCK
  PENDING_APPROVAL --> APPROVED
  PENDING_APPROVAL --> REJECTED
  APPROVED --> PACKAGING
  PACKAGING --> READY_FOR_PICKUP
  READY_FOR_PICKUP --> CALLED
  CALLED --> DELIVERED
  OUT_OF_STOCK --> [*]
  REJECTED --> [*]
  DELIVERED --> [*]
```

## Outbox publication

```mermaid
sequenceDiagram
  participant Service as Business operation
  participant DB as PostgreSQL
  participant Relay
  participant MQ as RabbitMQ
  Service->>DB: Commit state, history and outbox atomically
  Relay->>DB: Lock eligible event (SKIP LOCKED)
  Relay->>MQ: Publish persistent message, mandatory, stable event ID
  MQ-->>Relay: Correlated confirm and possible return
  alt Confirmed and routed
    Relay->>DB: Mark published and commit
  else Failure, return or timeout
    Relay->>DB: Record attempt and retry time
  end
  Note over Relay,MQ: A crash after confirmation can cause duplicate publication.
```

## Inbox consumption

```mermaid
sequenceDiagram
  participant MQ as RabbitMQ
  participant Listener
  participant Handler as Application handler
  participant DB as PostgreSQL
  MQ->>Listener: Deliver event
  Listener->>Handler: Validate envelope and delegate
  Handler->>DB: Claim (consumer, event ID) and create task in one transaction
  DB-->>Handler: Commit or rollback
  Handler-->>Listener: Return after commit
  Listener-->>MQ: Acknowledge after successful return
  Note over MQ,DB: Duplicate deliveries are possible, the inbox prevents repeat task effects.
```

## Database relationships

```mermaid
erDiagram
  MEDICATIONS ||--o{ PRESCRIPTION_ITEMS : contains
  PRESCRIPTIONS ||--|{ PRESCRIPTION_ITEMS : includes
  PRESCRIPTIONS ||--o{ STATUS_HISTORY : records
  PRESCRIPTIONS ||--o{ WORKFLOW_TASKS : has
  PRESCRIPTIONS ||--o{ OUTBOX_EVENTS : aggregate
  PRESCRIPTIONS ||--o{ IDEMPOTENCY_KEYS : result
  PROCESSED_MESSAGES }o--o{ OUTBOX_EVENTS : "deduplicates event IDs"
```

Outbox aggregate IDs and inbox event IDs are logical links, not foreign keys. PostgreSQL-specific SQL is used for claims, JSONB, the ticket sequence and relay locking; these operations need equivalent implementations when changing database engines.
