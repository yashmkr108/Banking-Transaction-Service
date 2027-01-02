# Banking Transaction Service

A production-oriented Spring Boot banking backend focused on **transactional correctness, concurrency control, security, idempotency, failure recovery, and reliable asynchronous processing**.

The project explores how financial systems maintain data consistency and security under concurrent requests, duplicate operations, transaction failures, and external service failures.

## Tech Stack

### Backend
- Java 21
- Spring Boot 4
- Spring Security
- Spring Data JPA / Hibernate
- Spring Retry
- MapStruct

### Database & Infrastructure
- PostgreSQL
- Flyway
- Docker

### Security
- JWT Authentication
- Refresh Token Mechanism
- Role-Based Access Control (RBAC)
- Method-Level Security

### Testing
- JUnit 5
- Mockito
- Spring Boot Test
- Testcontainers
- MockMvc

## Architecture

```text
Client
  |
  v
Security Layer
  |
  +-- JWT Authentication
  +-- Authorization (RBAC)
  +-- Method-Level Security
  |
  v
Transfer API
  |
  v
Idempotency
  |
  v
Transfer Orchestrator
  |
  v
+--------------------------------+
|       Transaction Boundary     |
|                                |
|  Account Locking               |
|  Balance Update                |
|  Transfer                      |
|  Ledger Entry                  |
|  Audit Log                     |
|  Outbox Event                  |
|                                |
+--------------------------------+
  |
  v
Commit
  |
  v
Outbox Worker
  |
  v
External Email Service
```

## Key Features

### 1. Transaction Management

- Atomic transfer execution using `@Transactional`
- PostgreSQL constraints for financial invariants
- Flyway-managed schema migrations
- Hibernate schema validation using `ddl-auto=validate`
- Consistent balance and ledger updates

### 2. Concurrency Control

- Pessimistic locking with `PESSIMISTIC_WRITE`
- Deterministic lock ordering to reduce deadlocks
- Protection against concurrent balance modifications
- Concurrent request handling and high-contention scenarios

### 3. Idempotency

- Idempotency-Key based request handling
- SHA-256 request fingerprinting
- Database-level unique constraints
- Duplicate request detection
- Safe handling of concurrent idempotency requests

### 4. Security

- JWT-based authentication
- Access token validation
- Refresh token mechanism
- Role-Based Access Control (RBAC)
- Method-level authorization
- Secured API endpoints
- Authentication and authorization enforcement

### 5. Failure Recovery & Retry

- Transaction rollback on failures
- Retry of transient failures using fresh transactions
- Deadlock and retry handling
- Recovery of pending transfers
- Failure handling for asynchronous processing

### 6. Transactional Outbox

- Atomic persistence of business state and outbox events
- Multiple workers using PostgreSQL `SKIP LOCKED`
- Stale-event recovery
- At-least-once delivery semantics
- Duplicate external delivery handling
- Reliable asynchronous event processing

### 7. Audit & Ledger

- Immutable ledger entries for completed transfers
- Transactional audit logging
- Transfer state management:

  `PENDING → COMPLETED / FAILED`

## Testing

Testing focuses on validating business correctness, transaction integrity, security enforcement, concurrency behavior, and failure recovery.

### Testing Technologies

- JUnit 5
- Mockito
- Spring Boot Test
- Testcontainers
- MockMvc

### Testing Areas

- Unit testing
- Integration testing
- Repository and database testing
- Security and authorization testing
- Concurrent transaction testing
- Transaction rollback testing
- Failure and retry testing

### Implemented Test Scenarios

- Concurrent transfers
- Concurrent idempotency requests
- Failure and retry recovery
- Duplicate transfer execution
- Deadlocks and retry handling
- 200 concurrent requests against the same account
- Multiple outbox workers
- Worker failure and stale-event recovery
- Duplicate external delivery

*Additional integration, security, and concurrency test coverage is being developed.*

## Core Domain

```text
Account
Transfer
LedgerEntry
IdempotencyRecord
AuditLog
OutboxEvent
```

## Running Locally

### 1. Start PostgreSQL

```bash
docker compose up -d
```

### 2. Configure Environment Variables

Configure the following application properties in your local environment.

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/banking
spring.datasource.username=${DB_USERNAME}
spring.datasource.password=${DB_PASSWORD}

spring.jpa.hibernate.ddl-auto=validate
spring.jpa.show-sql=true

spring.mail.host=smtp.gmail.com
spring.mail.port=587
spring.mail.username=${MAIL_USERNAME}
spring.mail.password=${MAIL_PASSWORD}

spring.mail.properties.mail.smtp.auth=true
spring.mail.properties.mail.smtp.starttls.enable=true

outbox.retry.max-attempts=${OUTBOX_RETRY_MAX_ATTEMPTS:3}

spring.jpa.open-in-view=false
```

Configure your JWT secrets and token-related properties using the application's expected configuration keys.

Do not commit actual database credentials, JWT secrets, refresh token secrets, or email credentials.

### 3. Run the Application

```bash
./mvnw spring-boot:run
```

Flyway migrations run automatically on startup.

### 4. Run Tests

```bash
./mvnw test
```

Run the full Maven verification lifecycle:

```bash
./mvnw verify
```

## What This Project Demonstrates

The project focuses on a fundamental backend engineering challenge:

> **How do you build a secure banking transaction system that maintains financial consistency when requests are concurrent, duplicated, retried, partially fail, or trigger external side effects?**

The core engineering principles behind this project are:

**Security + Transactions + Concurrency Control + Idempotency + Retry + Failure Recovery + Transactional Outbox + Automated Testing + Database Constraints**