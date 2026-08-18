# NotifyX 🚀

## Distributed Notification Infrastructure Platform

NotifyX is a production-oriented, event-driven notification platform designed to reliably deliver **Email, SMS, and Push notifications** at scale.

The project focuses on the engineering challenges that arise in distributed notification infrastructure: **asynchronous processing, idempotency, retries, failure recovery, provider failover, rate limiting, circuit breaking, priority handling, observability, concurrency, and load testing**.

> **Important:** Performance and reliability numbers shown in this repository are measured from actual benchmark runs. No synthetic production claims are used.

---

## 🎯 Why NotifyX?

A notification system looks simple at first:

```text
Request → Send Email
```

At scale, it becomes a distributed-systems problem:

```text
                    ┌──────────────────┐
                    │      Client      │
                    └────────┬─────────┘
                             │
                             ▼
                    ┌──────────────────┐
                    │   REST API       │
                    │ Notification API │
                    └────────┬─────────┘
                             │
                    Validation / Auth
                             │
                       Idempotency
                             │
                             ▼
                    ┌──────────────────┐
                    │   PostgreSQL     │
                    │ Source of Truth  │
                    └────────┬─────────┘
                             │
                             ▼
                    ┌──────────────────┐
                    │      Kafka       │
                    │ Event Backbone   │
                    └────────┬─────────┘
                             │
             ┌───────────────┼────────────────┐
             │               │                │
             ▼               ▼                ▼
       Email Workers    SMS Workers      Push Workers
             │               │                │
             └───────────────┼────────────────┘
                             │
                     Provider Strategy
                             │
                  ┌──────────┴──────────┐
                  ▼                     ▼
             Provider A            Provider B
                  │                     │
                  └──────────┬──────────┘
                             │
                    Retry / Backoff
                             │
                       ┌─────┴─────┐
                       │           │
                       ▼           ▼
                     Retry        DLQ
                                  │
                                  ▼
                              DLQ Replay

        ┌─────────────────────────────────────────┐
        │ Redis │ Prometheus │ Grafana │ Tracing │
        └─────────────────────────────────────────┘
```

NotifyX treats notification delivery as an **infrastructure problem**, not merely an API problem.

---

# ✨ Key Capabilities

### Core Delivery
- Email, SMS, and Push channels
- Asynchronous event-driven processing
- Kafka consumer groups
- Horizontally scalable workers
- Notification status tracking
- Delivery-attempt history

### Reliability
- Idempotent notification submission
- Duplicate-event protection
- Exponential-backoff retries
- Dead Letter Queue (DLQ)
- Safe DLQ replay
- Provider failover
- Circuit breaker
- Failure classification
- Graceful recovery

### Traffic Management
- Priority-aware processing
- Distributed rate limiting
- Backpressure-aware consumers
- Configurable provider limits

### Scheduling
- Scheduled notifications
- Persistent scheduling state
- Restart-safe execution
- Duplicate scheduling protection

### Observability
- Structured logging
- Micrometer metrics
- Prometheus
- Grafana dashboards
- Kafka consumer lag monitoring
- Provider latency/failure metrics
- OpenTelemetry tracing where enabled

### Engineering Quality
- Java 21
- Spring Boot
- PostgreSQL
- Redis
- Kafka
- Flyway migrations
- Docker Compose
- JUnit 5
- Mockito
- Testcontainers
- Integration testing
- Failure testing
- Load testing

---

# 🏗️ Architecture

NotifyX follows an event-driven architecture.

```text
Client
  │
  │ POST /api/v1/notifications
  ▼
Notification API
  │
  ├── Request validation
  ├── Idempotency check
  ├── Persistence
  │
  ▼
PostgreSQL
  │
  ▼
Kafka: notification.created
  │
  ├───────────────┬────────────────┐
  ▼               ▼                ▼
Email Worker   SMS Worker      Push Worker
  │               │                │
  └───────────────┼────────────────┘
                  ▼
          NotificationProvider
                  │
          ┌───────┴────────┐
          ▼                ▼
      Provider A       Provider B
          │
          ▼
     Success / Failure
          │
      ┌───┴───────────┐
      │               │
   Success         Retryable
                      │
                      ▼
                 Exponential
                    Backoff
                      │
                 Retry limit?
                  /       \
                No         Yes
                │           │
                ▼           ▼
             Retry         DLQ
                            │
                            ▼
                        DLQ Replay
```

---

# 🔄 End-to-End Request Flow

## 1. Client submits a notification

```http
POST /api/v1/notifications
```

Example:

```json
{
  "idempotencyKey": "order-123-payment-success",
  "recipient": "user@example.com",
  "channel": "EMAIL",
  "templateId": "PAYMENT_SUCCESS",
  "priority": "HIGH",
  "payload": {
    "orderId": "123",
    "amount": "499"
  }
}
```

The API validates the request and creates a notification record.

---

## 2. Idempotency is checked

If the same logical request arrives again:

```text
Request A
   │
   └── idempotencyKey = order-123-payment-success

Request B
   │
   └── idempotencyKey = order-123-payment-success
```

NotifyX ensures both requests do not create two logical notifications.

The database constraint remains the source-of-truth protection while Redis can provide a fast distributed lookup where appropriate.

---

## 3. Notification is persisted

The notification is stored in PostgreSQL before asynchronous processing continues.

Typical lifecycle:

```text
ACCEPTED
   ↓
QUEUED
   ↓
PROCESSING
   ↓
SENT
```

Failure path:

```text
PROCESSING
   ↓
FAILED
   ↓
RETRYING
   ↓
PROCESSING
```

Permanent failure:

```text
FAILED
   ↓
DLQ
```

---

## 4. Kafka receives the event

The notification event is published to Kafka.

Example topics:

```text
notification.created
notification.retry
notification.dlq
```

Kafka provides the asynchronous backbone between request ingestion and delivery workers.

Consumers are organized into consumer groups so additional worker instances can be added horizontally.

---

## 5. Worker processes the notification

A worker consumes the event and selects the appropriate provider:

```text
EMAIL → EmailProvider
SMS   → SmsProvider
PUSH  → PushProvider
```

The core notification logic depends on an abstraction rather than a concrete third-party provider.

---

# 🔁 Retry Strategy

Transient failures should not immediately become permanent failures.

NotifyX uses configurable exponential backoff.

Example:

```text
Attempt 1
   ↓
1 second
   ↓
Attempt 2
   ↓
2 seconds
   ↓
Attempt 3
   ↓
4 seconds
   ↓
Attempt 4
   ↓
8 seconds
   ↓
Maximum retries reached
   ↓
DLQ
```

Retry behavior is configurable using:

- maximum attempts
- base delay
- maximum delay
- retryable error types

Permanent business errors such as invalid recipients should not be retried indefinitely.

---

# ☠️ Dead Letter Queue

After retry exhaustion, a notification is moved to the DLQ.

The DLQ record retains useful diagnostic information such as:

```text
notificationId
original event
failure reason
attempt count
timestamps
provider response
last error
```

An operator can replay a DLQ message through an administrative API.

Replay is designed to remain safe under duplicate execution.

---

# 🔀 Provider Failover

NotifyX supports multiple providers for a channel.

Example:

```text
             Email Request
                   │
                   ▼
             Provider A
                   │
                FAILURE
                   │
                   ▼
             Provider B
                   │
                   ▼
                Success
```

Failover is not performed for every error.

The system distinguishes between:

```text
Retryable infrastructure failure
        ↓
Failover / Retry
```

and:

```text
Permanent business failure
        ↓
Do not blindly retry
```

---

# ⚡ Circuit Breaker

Repeated provider failures can create cascading failures.

NotifyX protects the system with a circuit breaker:

```text
             CLOSED
                │
          repeated failures
                ▼
              OPEN
                │
          cooldown period
                ▼
           HALF_OPEN
           /       \
       success     failure
          │           │
          ▼           ▼
       CLOSED       OPEN
```

When the circuit is open, requests are prevented from repeatedly hitting an unhealthy provider.

---

# 🚦 Distributed Rate Limiting

External providers typically impose rate limits.

NotifyX therefore supports distributed rate limiting using Redis.

Potential limits include:

```text
Per provider
Per channel
Per tenant/client
```

This prevents a traffic spike from overwhelming downstream providers.

The implementation and fallback behavior when Redis is unavailable are documented in:

`docs/rate-limiting.md`

---

# ⭐ Priority Processing

Notifications support:

```text
HIGH
MEDIUM
LOW
```

High-priority notifications should be processed ahead of lower-priority work where possible.

However, NotifyX also considers starvation.

For example:

```text
1000 LOW messages
        +
1 HIGH message
```

The HIGH message should not wait indefinitely behind continuously arriving LOW-priority traffic.

The chosen fairness strategy and trade-offs are documented in the design documentation.

---

# 🗄️ Data Model

Core entities include:

```text
Notification
DeliveryAttempt
NotificationTemplate
ProviderConfiguration
IdempotencyRecord
```

Example relationship:

```text
Notification
     │
     ├── DeliveryAttempt
     ├── DeliveryAttempt
     └── DeliveryAttempt
```

PostgreSQL acts as the persistent source of truth.

Flyway manages schema migrations.

Indexes and constraints are designed around actual query and concurrency patterns.

---

# 🔐 Consistency & Delivery Semantics

NotifyX does **not** claim magical exactly-once delivery.

Kafka and distributed systems can result in duplicate event processing.

The system therefore uses:

```text
At-least-once event processing
            +
Application-level idempotency
            =
Effectively-once business behavior
```

This distinction is intentional and is one of the core distributed-systems design decisions in NotifyX.

---

# 🧵 Concurrency

NotifyX explicitly handles concurrent scenarios including:

- duplicate API requests
- duplicate Kafka delivery
- multiple workers processing events
- concurrent retries
- DLQ replay
- cancellation while processing
- application restart during delivery

The design uses appropriate combinations of:

- database constraints
- transactions
- optimistic locking where appropriate
- atomic Redis operations
- Kafka consumer semantics

The system avoids relying on broad application-level locks such as global `synchronized` blocks.

---

# 📊 Observability

NotifyX exposes operational metrics including:

```text
notifications_received_total
notifications_sent_total
notifications_failed_total
notification_retry_total
notification_dlq_total

notification_processing_duration
provider_latency
provider_failure_total

kafka_consumer_lag
rate_limit_rejected_total
```

Monitoring stack:

```text
Application
    │
    ▼
Micrometer
    │
    ▼
Prometheus
    │
    ▼
Grafana
```

This makes it possible to inspect:

- throughput
- P50/P95/P99 latency
- error rate
- Kafka lag
- provider health
- retry volume
- DLQ volume
- resource utilization

---

# 🧪 Testing Strategy

Testing focuses on behavior and failure handling rather than only happy paths.

## Unit Tests

Examples:

- validation
- state transitions
- retry calculation
- provider selection
- priority logic
- failure classification

## Integration Tests

Testcontainers provides real instances of:

```text
PostgreSQL
Kafka
Redis
```

## Failure Tests

The system validates scenarios including:

```text
✓ Duplicate API request
✓ Concurrent duplicate request
✓ Duplicate Kafka message
✓ Provider timeout
✓ Provider 5xx
✓ Provider unavailable
✓ Provider failover
✓ Circuit breaker opening
✓ Retry exhaustion
✓ DLQ routing
✓ DLQ replay
✓ Worker failure/restart
✓ Kafka restart
✓ Redis failure
✓ Database transient failure
```

---

# 📈 Load Testing

Load testing is performed using a dedicated load-testing tool such as k6/Gatling.

Test stages:

```text
100 req/sec
      ↓
500 req/sec
      ↓
1K req/sec
      ↓
2K req/sec
      ↓
5K req/sec
```

Metrics collected:

```text
Throughput
P50 latency
P95 latency
P99 latency
Error rate
CPU
Memory
Kafka consumer lag
Database utilization
```

## Benchmark Results

> Results below are populated only from actual benchmark runs.

| Metric | Result |
|---|---:|
| Sustained throughput | TBD |
| P50 latency | TBD |
| P95 latency | TBD |
| P99 latency | TBD |
| Error rate | TBD |
| Kafka consumer lag | TBD |
| Maximum tested load | TBD |

The goal is not to claim an arbitrary number.

The goal is to identify the actual bottleneck, optimize it, and measure the improvement.

---

# 🔬 Performance Optimization

Performance work follows a measurement-driven process:

```text
Baseline
   ↓
Load Test
   ↓
Observe Metrics
   ↓
Identify Bottleneck
   ↓
Optimize
   ↓
Load Test Again
   ↓
Compare
```

Potential bottlenecks investigated include:

- database writes
- database connection pool
- Kafka partitions
- consumer concurrency
- provider latency
- Redis operations
- serialization/deserialization

Any performance improvement documented in this repository is backed by measured before/after results.

---

# 🛠️ Technology Choices

## Java 21

Provides a mature backend ecosystem and modern Java language/runtime capabilities.

## Spring Boot

Used for:

- REST APIs
- dependency injection
- configuration
- production integrations
- observability

## Kafka

Used as the asynchronous event backbone because notification delivery should not block the API request path.

## PostgreSQL

Used as the persistent source of truth for notification state, attempts, templates, and idempotency records.

## Redis

Used for distributed, low-latency operations such as rate limiting and selected short-lived/idempotency lookups.

## Docker

Provides reproducible local development and infrastructure setup.

## Prometheus + Grafana

Provides measurable operational visibility into system behavior.

---

# 📁 Repository Structure

```text
notifyx/
│
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── ...
│   │   │
│   │   └── resources/
│   │       ├── application.yml
│   │       └── db/migration/
│   │
│   └── test/
│       └── ...
│
├── docs/
│   ├── architecture.md
│   ├── api.md
│   ├── database.md
│   ├── kafka.md
│   ├── idempotency.md
│   ├── retry.md
│   ├── failure-handling.md
│   ├── rate-limiting.md
│   ├── scalability.md
│   ├── observability.md
│   ├── load-testing.md
│   └── tradeoffs.md
│
├── load-test/
│   └── ...
│
├── docker/
│   └── ...
│
├── docker-compose.yml
├── Dockerfile
├── pom.xml
└── README.md
```

---

# 🚀 Running Locally

## Prerequisites

Install:

- Java 21
- Maven
- Docker
- Docker Compose

## Start infrastructure

```bash
docker compose up -d
```

## Build

```bash
./mvnw clean verify
```

## Run the application

```bash
./mvnw spring-boot:run
```

Windows:

```bash
mvnw.cmd spring-boot:run
```

---

# 📡 Example API

## Create Notification

```http
POST /api/v1/notifications
Content-Type: application/json
Idempotency-Key: order-123-payment-success
```

```json
{
  "recipient": "user@example.com",
  "channel": "EMAIL",
  "templateId": "PAYMENT_SUCCESS",
  "priority": "HIGH",
  "payload": {
    "orderId": "123",
    "amount": "499"
  }
}
```

## Get Notification

```http
GET /api/v1/notifications/{notificationId}
```

## Cancel Notification

```http
POST /api/v1/notifications/{notificationId}/cancel
```

## Replay DLQ Notification

```http
POST /api/v1/dlq/{notificationId}/replay
```

---

# 📚 Engineering Documentation

Detailed design decisions are documented separately:

- [Architecture](docs/architecture.md)
- [API Design](docs/api.md)
- [Database Design](docs/database.md)
- [Kafka Design](docs/kafka.md)
- [Idempotency](docs/idempotency.md)
- [Retry Strategy](docs/retry.md)
- [Failure Handling](docs/failure-handling.md)
- [Rate Limiting](docs/rate-limiting.md)
- [Scalability](docs/scalability.md)
- [Observability](docs/observability.md)
- [Load Testing](docs/load-testing.md)
- [Design Trade-offs](docs/tradeoffs.md)

---

# 🧠 Key Design Decisions

### Why asynchronous processing?

Notification providers are external dependencies and can be slow or unavailable.

The API should acknowledge accepted work without keeping the client request blocked during delivery.

### Why Kafka?

Kafka decouples request ingestion from notification delivery and allows consumers to scale independently.

### Why PostgreSQL?

Notification state requires durable persistence, transactional updates, constraints, and queryability.

### Why Redis?

Some operations require low-latency distributed coordination, particularly rate limiting and selected short-lived state.

### Why at-least-once processing?

Distributed systems can redeliver messages. Instead of relying on an unrealistic global exactly-once guarantee, NotifyX uses idempotent business processing.

### Why DLQ?

Repeatedly failing messages should not block healthy traffic and should remain available for investigation and controlled replay.

---

# ⚠️ Current Limitations

NotifyX is a portfolio and engineering-learning project rather than a production service used by real customers.

Current limitations are explicitly tracked instead of being hidden.

Examples may include:

- external provider integrations initially represented by mock providers
- authentication/authorization requiring further hardening
- limited multi-region support
- no global traffic management
- no cross-region disaster recovery
- scheduling implementation limited to the current deployment model

These are documented areas for future evolution.

---

# 🗺️ Roadmap

### V1 — Core Pipeline

- [x] REST API
- [x] PostgreSQL persistence
- [x] Kafka producer
- [x] Kafka consumer
- [x] Provider abstraction
- [x] Basic Email delivery

### V2 — Reliability

- [ ] Idempotency
- [ ] Retry
- [ ] Exponential backoff
- [ ] DLQ
- [ ] DLQ replay
- [ ] Provider failover
- [ ] Circuit breaker

### V3 — Distributed Controls

- [ ] Redis integration
- [ ] Rate limiting
- [ ] Priority processing
- [ ] Fairness/starvation protection
- [ ] Scheduling

### V4 — Production Engineering

- [ ] Prometheus metrics
- [ ] Grafana dashboards
- [ ] OpenTelemetry
- [ ] Failure testing
- [ ] Load testing
- [ ] Performance optimization

### V5 — Scale & Evolution

- [ ] Multi-tenant architecture
- [ ] Advanced partitioning
- [ ] Multi-region architecture
- [ ] Disaster recovery
- [ ] Advanced provider routing

---

# 📌 Project Philosophy

NotifyX is built around a simple principle:

> **Don't claim that a system is scalable, reliable, or fault tolerant. Measure it, break it, understand the bottleneck, improve it, and measure it again.**

The project intentionally focuses on engineering trade-offs rather than the number of technologies used.

---

# 👨‍💻 Author

Built as a hands-on distributed-systems engineering project focused on:

**Backend Engineering • Distributed Systems • Event-Driven Architecture • Reliability • Performance • System Design**

