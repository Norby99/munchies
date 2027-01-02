# Automatic Testing

## Strategy

Tests follow the pyramid: many unit tests, fewer tests involving real infrastructure, and a few end-to-end scenarios.

| Level        | What it covers                                      | Test doubles                      | Why                                                            |
|--------------|-----------------------------------------------------|-----------------------------------|----------------------------------------------------------------|
| Unit         | Domain model, use cases, adapters in isolation      | Everything outside the unit       | Fast checks of business rules and error paths                  |
| Architecture | Dependencies between layers, placement of use cases | None, the source code is analysed | Keeps the hexagonal structure from eroding                     |
| Integration  | MongoDB adapters against a real database            | None                              | Queries, mapping and concurrency checks depend on the database |
| Component    | One service through its REST API                    | Other services                    | Acceptance criteria of a service, without deploying the others |
| End-to-end   | Whole system through the gateway                    | None                              | Services agree on contracts and are wired correctly            |

Kotlin services use Kotest and JUnit, with Konsist for architecture tests. Express services use Vitest.
The gateway has no business logic, so its unit tests focus on authentication, routing and forwarding.

## What each service has

| Service                     | Unit | Architecture | Integration      | Component |
|-----------------------------|------|--------------|------------------|-----------|
| `user-service`              | Yes  | Yes          | Yes              | Yes       |
| `restaurant-service`        | Yes  | Yes          | Yes              | Yes       |
| `order-service`             | Yes  | Yes          | Yes              | Yes       |
| `suggestion-service`        | Yes  | Yes          | Yes              | Yes       |
| `table-reservation-service` | Yes  | No           | Yes, run by hand | No        |
| `gateway-service`           | Yes  | No           | No               | No        |
| `payment-service`           | Yes  | No           | No               | No        |
| `scheduler-service`         | Yes  | No           | No               | No        |
| `notification-service`      | Yes  | No           | No               | No        |
| `frontend-service`          | No   | No           | No               | No        |

The frontend has no automated tests.

## Unit and architecture tests

They need no running infrastructure: repositories, the broker and other services are replaced by test doubles. They
cover corner cases as well as successful paths, such as a second payment of a paid order, a locked account, an
unreachable service or broker, and concurrent bookings of the same table.

## Integration and component tests

Kotlin services start MongoDB (and Kafka where needed) in disposable containers through Testcontainers, so these
tests only require Docker. Component tests call the service over HTTP and check both the response and the stored
state.

The integration test of `table-reservation-service` needs a running MongoDB, given by `MONGODB_TEST_URI`, and is
skipped without it. It is not run by Gradle nor by CI.

## End-to-end tests

They are written in Gherkin and run with Cucumber, in the `e2e-test` module. Gradle starts the whole system with
Docker Compose, runs the scenarios against the gateway over HTTPS, and then removes the stack. This is a
production-like environment built from the same service images, although on a single machine and without Kubernetes.

| Scenario             | What it checks                                                        |
|----------------------|-----------------------------------------------------------------------|
| Register user        | A new account receives a session and can be read                      |
| Update user profile  | Only the allowed changes are applied                                  |
| Create an order      | An authenticated client can order a dish from a restaurant            |
| Advance order status | The status advances and `notification-service` receives the event     |

Payments, table reservations, scheduling and suggestions have no end-to-end scenario.

## Load test

The scripts in `loadtest/` run k6 against a minikube deployment, to observe autoscaling and response times. It is
started by hand and is not part of CI.

## How to run

| Tests                 | Command                                                        |
|-----------------------|----------------------------------------------------------------|
| Unit and architecture | `./gradlew test`                                               |
| Integration           | `./gradlew integrationTest`                                    |
| Component             | `./gradlew componentTest`                                      |
| End-to-end            | `./gradlew e2eTest`                                            |
| Coverage thresholds   | `./gradlew koverVerify vitestCoverageVerify`                   |
| Table reservation DB  | `npm run integrationTest`, inside `table-reservation-service`  |
| Load                  | `loadtest/run.sh`, after the setup in `loadtest/README.md`     |

## Automation

On every push and pull request that changes more than documentation, GitHub Actions runs formatting checks, unit,
integration, component and end-to-end tests, and then verifies coverage. The minimum is 70%, except for
`scheduler-service`, which has no threshold. A Git hook also runs `check` before each push.

## Requirement coverage

For requirements marked _Partial_ in the [requirements](../02-requirements/requirements.md), only the behaviour that
exists is verified.

| Requirements              | Verified by                                                                              |
|---------------------------|------------------------------------------------------------------------------------------|
| `FR-A1` to `FR-A6`        | Unit and component tests of `user-service`, including account lock and verification keys |
| `FR-A7`, `FR-A8`, `NFR14` | Unit tests of `gateway-service`: roles, identity forwarding, expired and revoked tokens  |
| `FR-R1` to `FR-R7`        | Unit, integration and component tests of `restaurant-service`                            |
| `FR-O1` to `FR-O8`        | Unit, integration and component tests of `order-service`; slots in `scheduler-service`   |
| `FR-P1` to `FR-P3`        | Unit tests of `payment-service`, including the refusal of a second payment               |
| `FR-N1` to `FR-N3`        | Unit tests of `notification-service` consumers; end-to-end only for status changes       |
| `FR-T1`, `FR-T2`          | Unit and integration tests of `table-reservation-service`                                |
| `FR-S1` to `FR-S4`        | Unit, integration and component tests of `suggestion-service`                            |
| `NFR1`, `NFR2`            | Load test (see below)                                                                    |
| `NFR8`                    | Integration test of the event store: a stale version is rejected                         |

`NFR3` to `NFR7`, `NFR9` to `NFR13` and `NFR15` to `NFR19` have no dedicated row: they are not covered, or only in
part, by the tests above. See [Acceptance test](acceptance-test.md).
