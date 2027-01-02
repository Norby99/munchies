# Self-evaluation

- An individual section is required for each member of the group
- Each member must self-evaluate their work, listing the strengths and weaknesses of the product
- Each member must describe their role within the group as objectively as possible.
  It should be noted that each student is only responsible for their own section

## Gabos Norbert

### Role in the group

I was mainly responsible for `order-service`: its domain model, its REST API, its persistence and its tests.

I also worked on other parts of the system:

- **Payments**: once a payment succeeds, `payment-service` marks the order as paid and publishes an event.
- **Kafka**: the setup of the broker and of its topics, which are created by `notification-service` as their only
  consumer.
- **Notifications**: the events published when an order changes status, their consumption from Kafka in
  `notification-service`, and the live notifications sent to the browser over a WebSocket.
- **Deployment with Docker Compose**: the compose files for the services, the databases and the broker, and the Gradle
  tasks that start and stop the whole system with one command.
- **Automation of the tests that need Docker**: each level has its own Gradle task, which prepares the environment it
  needs and removes it at the end, with no manual step. The same tasks run in CI.
    - Integration tests: Testcontainers starts a disposable MongoDB instance, so the persistence code runs against a
      real database.
    - Component tests: besides MongoDB, the service itself is started on an embedded Micronaut server and called over
      HTTP, while the other microservices are mocked.
    - End-to-end tests: Docker Compose starts the whole system, the scenarios run against the gateway, and then the
      stack is removed.

### Strengths

- **Concurrent changes to an order are handled safely.** Each event has a unique position in the log of its order, so
  when two replicas change the same order, one succeeds and the other receives a conflict. This needs no locks and no
  coordination between replicas.
- **The order history is never lost.** The view used by queries can be rebuilt from the log, and it repairs itself at
  the next event if an update fails.
- **Failures are mostly confined.** If `restaurant-service` is down, new orders are refused because they cannot be
  priced, but existing ones can still be read and advanced. Events wait in the broker while `notification-service` is
  down.

### Weaknesses

- **Storing an order event and publishing it are not atomic.** If the broker is down, the status change is saved, but
  the caller gets an error and the notification is lost. An outbox table would solve this.
- **Commands are not idempotent.** After a timeout, a client cannot know whether its order was placed, and repeating
  the request may create a second one. Idempotency keys would be needed.
- **Workflows across services can stay incomplete.** If a payment succeeds but `order-service` cannot be reached, the
  failure is only logged, and nothing reconciles the two services.
- **Databases and broker are single instances**, so each of them is a single point of failure.
- **Order ownership is only partly checked.** Customers can read only their own orders, but the backend lets any logged
  user advance the status of any order: only the frontend prevents it.

### Personal reflection

The hardest and most time-consuming part was making all the technologies work together. Each of them is manageable on
its own, but the system combines services written in Kotlin and in TypeScript, contracts shared between the two
languages, Kafka, MongoDB and Docker, and much of the work was in the points where they meet. For example,
`notification-service` has to wait for the broker to be ready before consuming events, and a contract written in Kotlin
has to be usable from TypeScript too.

The main reason is that we merged the projects of several courses into a single one. Each course brought its own
requirements and technologies, and this clearly increased the complexity of the system: a choice made for one course
often affected the others.
