# Self-evaluation

## The product

These strengths and weaknesses concern the product as a whole. The gap behind each requirement that is not met yet is
listed under [Known gaps](../02-requirements/requirements.md#known-gaps).

### Strengths

- **One structure, two stacks.** The Kotlin and Express.js services share the same layering, and the Kotlin
  Multiplatform `-shared` modules let both use the same contracts.
- **Complexity only where it is needed.** Event sourcing and CQRS are confined to orders, and Kafka to notifications.
  The rest is plain persistence behind synchronous REST, which is easier to follow and to test.
- **Loosely coupled notifications.** Events carry all the data their consumer needs, so the notification service never
  calls back into the services producing them.
- **Data survives and stays separated.** Each persistent service owns its database, and concurrent updates to an order
  are not lost.
- **Observable.** Metrics, logs and traces are collected in one place.

### Weaknesses

- **Consistency across services is not guaranteed.** If an order cannot be marked as paid after a charge, the two
  services disagree, as there is no compensation.
- **Some state lives in memory.** The scheduler service loses bookings and delivery trips on restart, and a logout is
  only known to the gateway replica that handled it.
- **Failures are only partly isolated.** There are timeouts, but no circuit breaker.
- **Scaling was verified on a small part.** The load test only covers two endpoints of the gateway.
- **Heavy to run.** The whole system, with its databases, broker and monitoring, doesn't fit on a development laptop.

## Individual sections

### Alessandro Agosta

I worked mainly on `user-service`, with accounts and authentication, and on `suggestion-service`, with the
suggestions and order proposals based on a language model. I also contributed to `gateway-service` and the build logic and the documentation.

The assistant never orders anything without the confirmation of the customer, never places
the same order twice, and discards the dishes that the model invents. The language model sits behind a port, so the
system also runs, and is tested, without it.

The quality of the answers of the model can only be judged by hand, and suggestions have no
end-to-end scenario. Closed sessions are not shared among the replicas of the gateway.

Splitting the domain into services is the easy part: most of the effort goes into what happens
between them, in particular when the second step of an operation fails.

I fear that the project has grown too much in size and we, as a team, are facing burnout consequences.

### Norbert Gabos


### Emiliano Rattini

