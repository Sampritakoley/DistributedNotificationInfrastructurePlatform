# NOTIFYX - Distributed Notification Infrastructure Platform

NOTIFYX is a production-grade, event-driven notification infrastructure platform built to decouple notification submission from the intricacies of external delivery providers (Email, SMS, Push). 

It is designed to demonstrate scalable, reliable, and fault-tolerant system architecture patterns such as Transactional Outbox, Idempotency, Dead Letter Queues, Retries with Exponential Backoff, Circuit Breaking, and Distributed Rate Limiting.

## Architecture & Documentation

Please refer to the `docs/` folder for detailed design documentation:
- [Architecture](docs/architecture.md)
- [Tradeoffs](docs/tradeoffs.md)

## Tech Stack
- **Language:** Java 21
- **Framework:** Spring Boot 3.x
- **Database:** PostgreSQL (State, History, Idempotency fallback)
- **Cache / Distributed Lock:** Redis (Rate limiting, Idempotency)
- **Message Broker:** Apache Kafka (Asynchronous decoupling, Retries, DLQ)
- **Observability:** Prometheus, Grafana, Micrometer
- **Testing:** JUnit 5, Mockito, Testcontainers

## Local Development

### Requirements
- Docker and Docker Compose
- Java 21
- Maven

### Quick Start

To spin up the entire system (App, Postgres, Redis, Kafka, Prometheus, Grafana):
```bash
docker compose up -d --build
```

Wait a few moments for Kafka and the application to initialize.

### Test the API
```bash
curl -X POST http://localhost:8080/api/v1/notifications \
-H "Content-Type: application/json" \
-d '{
  "idempotencyKey": "order-123-payment",
  "recipient": "user@example.com",
  "channel": "EMAIL",
  "priority": "HIGH",
  "payload": {
    "orderId": "123",
    "amount": "499"
  }
}'
```

### Observability
- **Grafana**: http://localhost:3000 (admin/admin)
- **Prometheus**: http://localhost:9090

## Production Readiness Review (Self-Audit)
- **Architecture**: Decoupled, event-driven, scalable via Kafka consumer groups.
- **Reliability**: Transactional Outbox prevents message loss if Kafka drops. Circuit breakers prevent cascading failures.
- **Idempotency**: Multi-layered (Redis + DB constraints).
- **Concurrency**: Handled via JPA `@Version` optimistic locking to prevent lost updates.
- **Missing for True Production**: Needs real provider integrations (SendGrid/Twilio SDKs), a dedicated outbox table instead of querying the main table, and robust security/authentication on the API endpoints.
