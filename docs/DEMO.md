# Demo guide

Use synthetic data only. Staff endpoints have no authentication or authorization and the application is not suitable for real clinical use.

1. Start the stack with `docker compose up --build` and open <http://localhost:3000>. The backend health endpoint is <http://localhost:8080/actuator/health>.
2. In the staff registration form, select a medication and a positive quantity. The catalog displays demo stock.
3. Submit the prescription and open the private tracking link in another tab. Keep that link private.
4. In the staff approval queue, approve the ticket. Wait briefly for the packaging task.
5. In the packaging queue, start and complete preparation. Wait for the delivery task.
6. In the delivery queue, call the ticket. The tracking page should instruct the patient to proceed to the counter, and <http://localhost:3000/waiting-room> should show the ticket number.
7. Confirm delivery. The tracking page should show collection, and the ticket should disappear from the waiting room.

To demonstrate HTTP duplicate protection, use a fresh random UUID as `KEY`, choose an actual medication ID from `GET /api/medications`, and submit the same body twice with the same key. Both responses should contain the original ticket and token. Changing a quantity while reusing the key returns HTTP 409. Do not paste the token into public logs or messages.

```sh
curl -s http://localhost:8080/api/medications
# Replace the placeholders with a random UUID and a medication ID from the catalog.
curl -i -X POST http://localhost:8080/api/prescriptions \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: REPLACE-WITH-UUID' \
  -d '{"items":[{"medicationId":1,"quantity":1}]}'
# Repeat the identical command with the same key and body.
```

Automated tests exercise broker outage and recovery using isolated Testcontainers. Avoid stopping or deleting a shared development database or volume for a demo. See [VERIFICATION.md](VERIFICATION.md) for what has actually been checked.

The backend is a modular monolith with application ports and adapters. PostgreSQL owns state; the outbox publishes events with confirms and mandatory returns, while inbox records deduplicate consumers. Production use would require staff authentication and authorization, stronger privacy controls, operational monitoring, backup and recovery procedures, and clinical and security review.
