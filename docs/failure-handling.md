# Failure Handling & Fault Tolerance

NOTIFYX is designed to handle common distributed system failures gracefully.

## Simulated Failure Scenarios

### 1. Redis is Down (Cache/Rate Limit failure)
- **Effect:** The `IdempotencyService` catches the `RedisConnectionFailureException` and fails open (returns `true`). The system degrades to rely on the PostgreSQL `UNIQUE` constraint for idempotency.
- **Effect:** The `RateLimiterService` fails open to ensure critical notifications still go out, avoiding full system paralysis due to a rate limiter crash.

### 2. Kafka is Down
- **Effect:** The client API request still succeeds (202 Accepted) because we use the Transactional Outbox pattern. The request is safely persisted to PostgreSQL.
- **Recovery:** The `OutboxPoller` will continuously try to publish. Once Kafka recovers, the poller will flush the backlog.

### 3. PostgreSQL is Down
- **Effect:** API requests fail immediately with a 500 error. The client must retry.
- **Why:** We cannot safely accept a notification without a durable source of truth.

### 4. External Provider Timeout (e.g. SendGrid is slow)
- **Effect:** The Resilience4j Circuit Breaker tracks the timeouts. If the threshold (e.g., 50%) is breached, the circuit opens.
- **Recovery:** The `ProviderManager` automatically falls back to `MockEmailProvider2`. 

### 5. Worker Pod Crash
- **Effect:** The Kafka message offset is not committed. 
- **Recovery:** Another worker in the Consumer Group will re-process the message (at-least-once delivery). Optimistic Locking (`@Version`) prevents duplicate state updates in the database.
