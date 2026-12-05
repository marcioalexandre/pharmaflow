# Pharmacy Flow — Product intent

## Problem
Patients waiting for medication need to know whether their prescription has been received, reviewed, prepared or called for collection. Pharmacy staff need a reliable workflow that does not lose orders, oversell inventory or duplicate work.

## Product vision
A patient-first, mobile-friendly pharmacy ordering system that makes an asynchronous workflow feel immediate and understandable. Staff can coordinate prescription approval, preparation and handover without relying on the message broker as a human task list.

## Users and priorities
1. Patient: clear progress, privacy, accessible language and actionable next steps.
2. Pharmacist: accurate stock verification, approval/rejection, calling and delivery.
3. Packager: clear, actionable preparation tasks.

## Success criteria
- A complete prescription-to-handover journey works from a fresh local setup.
- Patients see committed progress without manual refresh, and recover after disconnecting.
- Inventory never becomes negative; duplicate requests or messages do not repeat business effects.
- Temporary broker failure does not lose committed workflow events.
- An evaluator can understand, run and test the solution using the README.

These are acceptance goals, not measured production outcomes. No fabricated wait estimates, availability promises or regulatory compliance claims.

## Priorities and trade-offs
The challenge is time-boxed to 2–5 hours. Favor a working vertical slice, patient clarity, data correctness and demonstrable failure recovery. Simplify optional visual polish before weakening consistency. Kotlin and RabbitMQ are required. PostgreSQL is authoritative; use transactional outbox/inbox and persistent HTTP idempotency. No Redis or distributed transactions in the MVP. Kotest is the backend test framework.

## Maintainability intent
Use Kotlin targeting Java 21 LTS and a modular monolith with one deployable backend. Keep business modules cohesive without introducing independent services.

Keep business rules independent of frameworks and persistence through lightweight hexagonal architecture. Separate external API contracts, domain models and database representations so changes to transport or ORM do not unnecessarily change business logic. Favor portable relational access where practical, while prioritizing reliable transactions and a working PostgreSQL implementation within the timebox.

## Boundaries
Single pharmacy, synthetic data, demonstration-only staff access, no clinical validation, payments, production authentication, SMS or multi-pharmacy support. QR codes and animations are optional. The waiting-room display exposes called ticket numbers only.

## Document roles
REQUIREMENTS.md defines scope and acceptance goals; SPEC.md defines observable behavior; ARCHITECTURE.md defines implementation contracts; AGENTS.md defines agent workflow. Resolve contradictions explicitly before implementing; do not silently broaden scope.

## Technology intent

Choose a single deployable modular monolith with hexagonal boundaries because the project is small and the delivery timebox is limited to 2–5 hours. Kotlin on Java 21, Spring Boot 4, Gradle, Flyway, Hibernate ORM and MapStruct support a maintainable solution without separate services. Immutable DTOs make HTTP contracts explicit. Keep business behavior independent of these implementation choices.

## Reproducible delivery
Make the project easy for an evaluator to run and test. Isolate local, automated test and deployment configuration without provisioning extra environments. Prefer reliable one-command startup and real infrastructure integration tests over deployment complexity.
