# Delivery Order Service Architecture

This document describes the delivery-order-service from startup through a complete order lifecycle.

## 1. Purpose

The delivery-order-service owns:

- Delivery orders
- Delivery attempts
- Proof of delivery
- HTTP APIs used by shops and riders
- Messages sent to the rider-service
- Assignment results received from the rider-service

The service runs on port `8081`.

It has no HTTP dependency on the rider-service. Both services communicate through JMS queues.

## 2. Technology stack

| Area | Technology |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot 3.3.5 |
| HTTP | Spring MVC |
| Persistence | Spring Data JPA and Hibernate |
| Database | MySQL |
| Messaging | ActiveMQ Artemis with Spring JMS |
| API documentation | springdoc OpenAPI/Swagger |
| Health monitoring | Spring Actuator |
| Validation | Jakarta Bean Validation |
| Build tool | Gradle |
| Unit testing | JUnit 5 and Mockito |

The dependencies are defined in [build.gradle](build.gradle).

## 3. External infrastructure

The project uses two external systems:

```text
HTTP clients
     |
     v
delivery-order-service :8081
     |                 |
     | JDBC            | JMS
     v                 v
MySQL :3306      Artemis :61616
  delivery DB     delivery queues
```

### MySQL

The application connects to:

```text
Database: delivery
User: delivery_user
Password: delivery_pass
```

These values are in [application.yml](src/main/resources/application.yml).

The database is an application dependency. Docker Compose is not required to create it if MySQL is already running locally and has the database and user.

The Docker Compose configuration in [docker-compose.yml](docker-compose.yml) initializes MySQL and Artemis together. This creates:

- `delivery` as the database
- `delivery_user` as the application user
- `delivery_pass` as the application password

MySQL initialization happens only when the configured Docker volume is initialized for the first time.

Existing local MySQL data may also be used. In that situation, create the database and grant access manually:

```sql
CREATE DATABASE IF NOT EXISTS delivery;
CREATE USER IF NOT EXISTS 'delivery_user'@'%' IDENTIFIED BY 'delivery_pass';
GRANT ALL PRIVILEGES ON delivery.* TO 'delivery_user'@'%';
FLUSH PRIVILEGES;
```

### ActiveMQ Artemis

Artemis is used for asynchronous communication.

Its broker ports are:

- `61616`: JMS producer and consumer connection
- `8161`: Artemis web console

The JMS configuration in [application.yml](src/main/resources/application.yml) connects using:

```text
User: admin
Password: admin
```

The Artemis console is normally available at:

```text
http://localhost:8161/console
```

## 4. Running the service

Start Docker infrastructure:

```powershell
docker compose up -d
```

Run the delivery service:

```powershell
.\gradlew.bat bootRun
```

Run unit tests:

```powershell
.\gradlew.bat test
```

Application URLs:

| Purpose | URL |
|---|---|
| Swagger UI | http://localhost:8081/swagger-ui.html |
| OpenAPI JSON | http://localhost:8081/v3/api-docs |
| Health | http://localhost:8081/actuator/health |

Stop Docker infrastructure:

```powershell
docker compose down
```

## 5. Package structure

```text
com.quickdrop.delivery
├── DeliveryApplication.java
├── api
├── common
├── dto
├── infrastructure
├── messaging
├── order
├── repo
└── service
```

### Application package

[DeliveryApplication.java](src/main/java/com/quickdrop/delivery/DeliveryApplication.java) starts Spring Boot and component scanning.

Spring scans the `com.quickdrop.delivery` package and all subpackages, including `dto`, `repo` and `service`.

### `api`

The `api` package contains HTTP controllers.

- [OrderController.java](src/main/java/com/quickdrop/delivery/api/OrderController.java)

The controller accepts HTTP requests, validates request DTOs and delegates to `OrderService`. It does not contain order state logic or database code.

### `dto`

The top-level `dto` package holds HTTP request and response types, separate from the controller package. Each payload type has its own Java record:

| File | Used for |
|---|---|
| [CreateOrderRequest.java](src/main/java/com/quickdrop/delivery/dto/CreateOrderRequest.java) | New order input and nested validation |
| [AddressRequest.java](src/main/java/com/quickdrop/delivery/dto/AddressRequest.java) | Address fields used in the create request and order response |
| [DeliveryWindowRequest.java](src/main/java/com/quickdrop/delivery/dto/DeliveryWindowRequest.java) | Delivery date and slot |
| [DeliverRequest.java](src/main/java/com/quickdrop/delivery/dto/DeliverRequest.java) | OTP and received-by name |
| [FailRequest.java](src/main/java/com/quickdrop/delivery/dto/FailRequest.java) | Delivery failure reason |
| [CreatedOrderResponse.java](src/main/java/com/quickdrop/delivery/dto/CreatedOrderResponse.java) | Create response, including the one-time OTP |
| [OrderResponse.java](src/main/java/com/quickdrop/delivery/dto/OrderResponse.java) | Order detail/list output, built from entities |
| [AttemptResponse.java](src/main/java/com/quickdrop/delivery/dto/AttemptResponse.java) | One delivery attempt in an order response |
| [ProofResponse.java](src/main/java/com/quickdrop/delivery/dto/ProofResponse.java) | Proof details for a delivered order |
| [PageResponse.java](src/main/java/com/quickdrop/delivery/dto/PageResponse.java) | Generic page wrapper for the order list |

`OrderResponse.from(...)` converts a domain entity and optional proof entity to response records. This keeps JPA entities out of the HTTP response.

### `common`

The `common` package contains shared HTTP behavior.

- [Errors.java](src/main/java/com/quickdrop/delivery/common/Errors.java)

It maps application exceptions and validation errors to a single `ProblemDetail` response format.

### `infrastructure`

The `infrastructure` package contains technical behavior that supports requests but is not order business logic.

- [RequestIdFilter.java](src/main/java/com/quickdrop/delivery/infrastructure/RequestIdFilter.java)

The filter creates or reads the request ID and stores it in SLF4J MDC. The detailed lifecycle is in [Request ID tracing](#12-request-id-tracing).

### `messaging`

The `messaging` package contains JMS transport contracts, sending, receiving and retry-related logging.

- [Messages.java](src/main/java/com/quickdrop/delivery/messaging/Messages.java)
- [Publisher.java](src/main/java/com/quickdrop/delivery/messaging/Publisher.java)
- [ResultListener.java](src/main/java/com/quickdrop/delivery/messaging/ResultListener.java)
- [ProcessedMessage.java](src/main/java/com/quickdrop/delivery/messaging/ProcessedMessage.java)
- [JmsConfig.java](src/main/java/com/quickdrop/delivery/messaging/JmsConfig.java)

Business handling lives in `service`; persistence interfaces live in `repo`. Their roles are described in [JMS message processing](#11-jms-message-processing).

### `order`

The `order` package contains the JPA entities and order domain state.

- [DeliveryOrder.java](src/main/java/com/quickdrop/delivery/order/DeliveryOrder.java)
- [DeliveryAttempt.java](src/main/java/com/quickdrop/delivery/order/DeliveryAttempt.java)
- [ProofOfDelivery.java](src/main/java/com/quickdrop/delivery/order/ProofOfDelivery.java)

### `repo`

The `repo` package contains Spring Data JPA interfaces. These are the persistence boundary used by the services.

- [OrderRepository.java](src/main/java/com/quickdrop/delivery/repo/OrderRepository.java)
- [ProofRepository.java](src/main/java/com/quickdrop/delivery/repo/ProofRepository.java)
- [ProcessedMessageRepository.java](src/main/java/com/quickdrop/delivery/repo/ProcessedMessageRepository.java)

### `service`

The `service` package coordinates application use cases and business handling.

- [OrderService.java](src/main/java/com/quickdrop/delivery/service/OrderService.java) coordinates REST-triggered order operations, persistence and outgoing messages.
- [ResultHandler.java](src/main/java/com/quickdrop/delivery/service/ResultHandler.java) applies incoming assignment results and records their message IDs.

## 6. REST request flow

```text
Client
  |
  | HTTP
  v
RequestIdFilter
  |
  v
OrderController
  |
  | validates DTO
  v
OrderService
  |
  +--> OrderRepository
  |       |
  |       v
  |     MySQL
  |
  +--> Publisher
          |
          v
        Artemis
```

For a create request:

1. `RequestIdFilter` reads or creates `X-Request-Id`.
2. The controller validates the request body.
3. `OrderService` checks the idempotency key.
4. A new order is created in `CREATED` status.
5. The temporary UUID is replaced with `DL-0001`, `DL-0002`, and so on.
6. `OrderRepository` saves the order.
7. `Publisher` sends `AssignmentRequested`.
8. The controller returns the order number and OTP.

The idempotency key makes repeated creates return the same order and prevents a second assignment request.

## 6.1 Infrastructure files and what they configure

These files are the Spring Boot and local dependency wiring for the service:

| File | What it does |
|---|---|
| [DeliveryApplication.java](src/main/java/com/quickdrop/delivery/DeliveryApplication.java) | Starts Spring Boot. Its package is the root for component scanning, so the `api`, `dto`, `order`, `repo`, `service`, `messaging`, `common` and `infrastructure` subpackages are discovered automatically. |
| [application.yml](src/main/resources/application.yml) | Sets port `8081`; MySQL URL/user/password; Hibernate schema validation; SQL schema initialization; Artemis connection; Actuator health exposure; and the log pattern that prints the MDC request ID. |
| [application-test.yml](src/main/resources/application-test.yml) | The `test` profile uses an in-memory H2 database, Hibernate-generated schema, and disables JMS listener startup and JMS health checks. It does not require a separate MySQL test database. |
| [schema.sql](src/main/resources/schema.sql) | Creates the delivery tables and indexes. `spring.sql.init.mode: always` runs this SQL during startup. Hibernate's `ddl-auto: validate` then checks that the entity mappings fit the schema; Hibernate does not generate tables. |
| [docker-compose.yml](docker-compose.yml) | Defines local MySQL and Artemis containers, their ports and development credentials. MySQL creates the `delivery` database and user when initializing a new data directory. Artemis is configured for four total delivery attempts (the original delivery plus three redeliveries) before the DLQ. |
| [build.gradle](build.gradle) | Declares Spring Boot, Java 17, web/JPA/validation/JMS/Actuator/Swagger dependencies, MySQL and H2 drivers, and test dependencies. |

The important distinction is that Docker Compose starts the dependencies; it does not start the Spring application. `.\gradlew.bat bootRun` starts the delivery application separately.

To start the application with the test profile, run:

```powershell
.\gradlew.bat bootRun --args='--spring.profiles.active=test'
```

The test profile uses an ephemeral in-memory database; data disappears when the process stops. The ordinary `bootRun` command continues to use MySQL and Artemis from `application.yml`.

### Spring transaction and messaging wiring

- `OrderService` and `ResultHandler` are Spring `@Service` classes; their write methods run inside Spring database transactions.
- `ResultListener` is registered by `@JmsListener` for `ld.assignment.result`.
- `Publisher` uses Spring's `JmsTemplate` to send text messages.
- `spring.jms.template.session.transacted: true` configures transacted JMS template sessions.
- No XA/JTA or transactional outbox is configured. Therefore a database transaction and a JMS send are not guaranteed to commit or roll back as one atomic cross-system transaction. This is a reliability gap relative to the assignment's "same transaction" requirement; a transactional outbox or coordinated transaction would be needed to guarantee that.

## 7. JPA and database model

The schema is in [schema.sql](src/main/resources/schema.sql).

Hibernate uses `ddl-auto=validate`, which means Hibernate does not generate the final schema. The SQL file must match the JPA entities.

```text
delivery_order
  ├── many delivery_attempt
  └── optional proof_of_delivery
```

### `delivery_order`

Stores:

- Unique order number
- Status
- Weight
- Four-digit OTP
- Rider ID and copied rider name
- Attempt count
- Optional idempotency key
- JPA version
- Embedded address
- Embedded delivery window

The address zone is the first three digits of the pincode.

Indexes support filtering by:

- Status
- Zone and window date

### `delivery_attempt`

Stores an immutable attempt:

- Attempt number
- Outcome
- Failure reason
- Timestamp

Attempts are never updated. A successful or failed attempt creates one new row.

### `proof_of_delivery`

Stores proof for an order:

- Received-by name
- Delivery timestamp

This table uses the order ID as the proof key.

### `processed_message`

Stores assignment-result message IDs that have been processed.

This is the database inbox used for JMS duplicate detection.

## 8. Order state machine

[DeliveryOrder.java](src/main/java/com/quickdrop/delivery/order/DeliveryOrder.java) owns state transitions.

```text
CREATED
  ├── assignment result: ASSIGNED -> ASSIGNED
  └── cancel -> CANCELLED

ASSIGNED
  ├── rider starts -> OUT_FOR_DELIVERY
  └── cancel -> CANCELLED

OUT_FOR_DELIVERY
  ├── correct OTP -> DELIVERED
  └── fail
        ├── first failure -> CREATED
        │                 + next-day delivery window
        │                 + new assignment request
        └── second failure -> FAILED
```

Only first and second failure attempts have special behavior. Other state transitions throw a conflict.

The state rules are kept in the domain entity so they can be tested without Spring.

## 9. Create and assignment flow

```text
Shop
  |
  | POST /api/orders
  v
delivery-order-service
  |
  | save order
  | JMS AssignmentRequested
  v
ld.assignment.requested
  |
  v
rider-service
  |
  | select rider
  | save assignment
  | JMS AssignmentResult
  v
ld.assignment.result
  |
  v
delivery-order-service
  |
  | ASSIGNED: store rider and change status
  | NO_RIDER: remain CREATED
  v
MySQL
```

The delivery service publishes the request without calling the rider-service over HTTP.

The rider-service receives it, applies rider selection rules, and publishes an assignment result.

The delivery service listener processes the result and updates the order.

## 10. JMS queue contracts

### `ld.assignment.requested`

Logical type: `AssignmentRequested`

```json
{
  "messageId": "uuid",
  "orderNo": "DL-0001",
  "zone": "411",
  "windowDate": "2026-12-22",
  "slot": "MORNING",
  "weightKg": 2.0
}
```

Sent when an order is created or re-queued after the first failure.

### `ld.assignment.result`

Logical type: `AssignmentResult`

```json
{
  "messageId": "uuid",
  "orderNo": "DL-0001",
  "outcome": "ASSIGNED",
  "riderId": 7,
  "riderName": "Ravi"
}
```

Possible outcomes:

- `ASSIGNED`
- `NO_RIDER`

`AssignmentResult` is consumed by [ResultListener.java](src/main/java/com/quickdrop/delivery/messaging/ResultListener.java).

### `ld.order.closed`

Logical type: `OrderClosed`

```json
{
  "messageId": "uuid",
  "orderNo": "DL-0001",
  "riderId": 7,
  "reason": "DELIVERED"
}
```

Possible reasons:

- `DELIVERED`
- `FAILED`
- `CANCELLED`

This queue tells the rider-service to close or release the relevant rider assignment.

## 11. JMS message processing

### What each messaging file is responsible for

#### `Messages.java`: payload shapes

This file defines the Java records used as the JSON bodies:

- `AssignmentRequested`: sent from delivery to rider-service with order number, zone, window, slot and weight.
- `AssignmentResult`: sent from rider-service to delivery with outcome and, when assigned, rider details.
- `OrderClosed`: sent from delivery to rider-service when a rider assignment must be released.
- `Outcome`: the assignment result values `ASSIGNED` and `NO_RIDER`.

The two services keep their own copies of these records. The JSON contract and logical type are what they share; they do not share Java classes or class names over the broker.

#### `Publisher.java`: outgoing messages

`OrderService` calls this component after a relevant order change.

1. `assignmentRequested(order)` creates a new UUID message ID and copies the order number, zone, delivery date, slot and weight into an `AssignmentRequested`.
2. `orderClosed(order, riderId, reason)` creates a UUID message ID and an `OrderClosed` payload.
3. The private `send(...)` method serializes the payload with Jackson into JSON text.
4. It creates a JMS `TextMessage` and sets `_type` to the logical type (`AssignmentRequested` or `OrderClosed`).
5. It copies the current MDC request ID into the JMS property `requestId`.
6. `JmsTemplate` sends the message to the named Artemis queue.

The JSON body carries business data. `_type` and `requestId` are broker message properties, not JSON fields. The current result listener selects the Java payload type from its queue and does not inspect `_type`.

`assignmentRequested` is called when creating an order and when the first failed attempt re-queues it. `orderClosed` is called on cancellation (if the order has a rider), delivery, and failure. On a first failure, the old assignment is closed before the new request is sent.

#### `ResultListener.java`: incoming JMS message boundary

Spring registers `onResult` as the consumer for `ld.assignment.result` because of `@JmsListener(destination = "ld.assignment.result")`.

For each broker delivery, it:

1. Reads the JMS `requestId` property and places it in MDC so listener logs can be correlated with the originating HTTP request.
2. Reads the text body and asks Jackson to deserialize it as `Messages.AssignmentResult`.
3. Checks that `messageId`, `orderNo` and `outcome` are present. Missing required fields are treated as malformed input.
4. Calls `ResultHandler.handle(...)` for valid payloads.
5. If parsing, validation or handling throws, checks `JMSXDeliveryCount`. Once the delivery count is greater than `JmsConfig.MAX_RETRIES`, it logs `message.failed` before rethrowing.
6. Rethrows the exception so the JMS listener container/broker can redeliver or ultimately dead-letter the message.
7. Removes `requestId` from MDC in `finally`, including on failure, to avoid leaking it to work that reuses the same thread.

Only the assignment-result queue is consumed by this delivery service. `ld.assignment.requested` and `ld.order.closed` are published for rider-service consumers.

#### `ResultHandler.java`: assignment result business logic

This Spring service in the `service` package handles a successfully parsed assignment result inside a database transaction:

1. Checks `ProcessedMessageRepository` in `repo` for the incoming `messageId`.
2. If already present, logs `message.duplicate` and returns without changing the order.
3. Otherwise records the message ID and processing time.
4. Looks up the order by `orderNo`.
5. If the order does not exist or is no longer `CREATED`, logs `assignment.ignored` and makes no order change.
6. If outcome is `NO_RIDER`, logs `assignment.no_rider`; the order stays `CREATED`.
7. If outcome is `ASSIGNED`, invokes the domain transition to store rider ID/name and set status to `ASSIGNED`.

Because message recording and order updates are in the same database transaction, a database failure rolls both changes back. On redelivery, the message can then be attempted again.

#### `ProcessedMessage.java` and `ProcessedMessageRepository.java`: duplicate protection

`ProcessedMessage` in `messaging` maps to the `processed_message` table. Its primary key is `messageId`. `ProcessedMessageRepository` in `repo` checks for and saves that key.

This is consumer idempotency: if Artemis delivers the same result more than once, the handler avoids applying the same assignment twice. It does not deduplicate outgoing messages.

#### `JmsConfig.java` and broker retry settings

`JmsConfig.MAX_RETRIES` is `3`. The listener uses it to decide when to emit the final `message.failed` log.

The actual redelivery/DLQ policy is configured on the Artemis container in `docker-compose.yml`, not by this Java class. The broker allows four total deliveries: initial delivery plus three redeliveries. Once exhausted, it routes the message to the dead-letter queue. `JmsConfig` does not itself configure the broker.

### End-to-end message example

```text
1. Shop POSTs order with X-Request-Id: req-123
2. OrderService saves order, then calls Publisher.assignmentRequested
3. Publisher sends JSON to ld.assignment.requested
      JMS properties: _type=AssignmentRequested, requestId=req-123
4. Rider-service consumes and selects a rider (implemented in the separate service)
5. Rider-service publishes AssignmentResult to ld.assignment.result
6. ResultListener receives the text message and restores req-123 in MDC
7. Jackson creates Messages.AssignmentResult
8. ResultHandler deduplicates messageId and updates the order
9. Handler transaction commits; listener returns; broker considers it handled
```

For malformed JSON or missing required fields, steps 7-8 fail; the listener logs and rethrows, so the broker retry/DLQ policy applies. A valid `NO_RIDER` is not a processing error: it is recorded as processed and the order remains `CREATED`.

## 12. Request ID tracing

### What `RequestIdFilter.java` does

`RequestIdFilter` extends Spring's `OncePerRequestFilter`, so it runs once for each HTTP request through the servlet filter chain.

1. It reads the incoming `X-Request-Id` header.
2. If that header is missing or blank, it generates a UUID.
3. It puts the ID in SLF4J's MDC map using the key `requestId`. MDC is thread-local logging context; it makes the value available to log statements without passing it through every method parameter.
4. It writes the chosen ID to the outgoing `X-Request-Id` response header. The caller can use it when reporting a problem.
5. It calls `chain.doFilter(...)`, which hands control to the rest of Spring MVC: controller, service and response handling.
6. In a `finally` block it removes `requestId` from MDC, whether the request succeeded or threw an exception. Servlet threads are reused, so cleanup prevents one request's ID appearing on a later request's logs.

The controller's optional `X-Request-Id` parameter is not the source of the ID; the filter handles it before controller dispatch. The controller parameter only makes the header visible in the endpoint signature/documentation.

### How the ID travels across HTTP and JMS

```text
HTTP request header
       |
       v
RequestIdFilter -> MDC["requestId"] -> application log pattern
                                      |
                                      v
                               Publisher reads MDC
                                      |
                                      v
                         JMS property "requestId"
                                      |
                                      v
                       ResultListener restores MDC
                                      |
                                      v
                          listener/handler log lines
```

The log pattern is configured in `application.yml` as `%X{requestId:-}`. If there is no request ID in MDC, it prints an empty fallback.

This service preserves the request ID property on messages it publishes. The rider-service must also copy the property to its result message for the return leg to retain the original ID. If it does not, the result listener has no original ID to restore.

The filter and listener both clean MDC in `finally`; this is important because servlet and JMS listener threads are pooled and reused.

## 13. Logging

SLF4J logging is used.

Business event names include:

- `order.created`
- `assignment.requested`
- `assignment.made`
- `assignment.no_rider`
- `delivery.completed`
- `delivery.failed`
- `message.duplicate`
- `message.failed`

The log pattern includes the request ID.

Logging rules:

- Never log the OTP
- Mask phone numbers, showing only the final four digits
- Log wrong OTP attempts as warnings
- Log no-rider results as warnings
- Log final DLQ failures as errors

## 14. Error responses

One [Errors.java](src/main/java/com/quickdrop/delivery/common/Errors.java) advice handles REST errors.

It returns `application/problem+json`.

Examples:

| Situation | HTTP status |
|---|---|
| Bean validation failure | `400` |
| Invalid sort field | `400` |
| Unknown order | `404` |
| Wrong OTP | `409` |
| Invalid state transition | `409` |
| Optimistic lock conflict | `409` |
| Idempotency conflict or integrity violation | `409` |

Validation field messages are returned in the ProblemDetail `errors` property.

## 15. REST endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| `POST` | `/api/orders` | Create an order |
| `GET` | `/api/orders/{orderNo}` | Get order, attempts and proof |
| `GET` | `/api/orders` | Search and page orders |
| `POST` | `/api/orders/{orderNo}/cancel` | Cancel an eligible order |
| `POST` | `/api/orders/{orderNo}/start` | Start delivery |
| `POST` | `/api/orders/{orderNo}/deliver` | Deliver with OTP |
| `POST` | `/api/orders/{orderNo}/fail` | Record a failed attempt |

List sorting is restricted to:

- `orderNo`
- `weightKg`
- `windowDate`

Other sort fields must produce `400 Bad Request`.

## 16. Unit tests

The unit test entry point is [DeliveryTest.java](src/test/java/com/quickdrop/delivery/DeliveryTest.java).

The tests use:

- Plain JUnit 5
- Mockito
- Direct domain/service construction
- Mock repositories
- A real `Publisher` with mocked `JmsTemplate` for the create/message contract test

The unit tests do not start Spring and do not connect to either database or broker. The separate `test` profile is available for running the application against H2 without a manually created database.

The suite includes an unknown-order assignment-result case and verifies that creating an order sends one JSON `AssignmentRequested` message to `ld.assignment.requested`. Reusing an idempotency key verifies no new save or JMS send occurs.

## 17. Verification performed

The restructuring and application setup were verified with:

- `gradlew test`
- Docker Artemis startup
- Local MySQL database and user setup
- `bootRun`
- `/actuator/health`
- Swagger UI
- Creating an order
- Reading the order
- Repeating the idempotency key
- Starting with the `test` profile and H2

At verification time:

- All 12 unit tests passed
- The application started on port `8081`
- Database health was `UP`
- Swagger UI returned HTTP `200`
- `DL-0001` was created and returned correctly
- Repeating the idempotency key returned `DL-0001` and did not create a second order
- The `test` profile connected to H2 and started without MySQL or an active JMS listener
