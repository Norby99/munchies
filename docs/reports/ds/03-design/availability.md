# Availability

## Caching

No dedicated cache server is used. Most reads are served by indexed queries on a dedicated database, and a shared cache
would add an invalidation problem, in a system where order status must always be up to date.

Caching is used only in specific places:

| Mechanism           | Where                | Why                                                                |
|---------------------|----------------------|--------------------------------------------------------------------|
| Response cache      | `suggestion-service` | A repeated suggestion request does not pay for another model call  |
| Menu cache          | `suggestion-service` | A repeated request does not fetch the menu from the catalogue again |
| Order views         | `order-service`      | They act as a cache of the event log, sparing a replay on each read |
| Cart in the browser | Web client           | The draft of an order survives an expired session or a page reload |

The suggestion caches are kept in the memory of each replica: they are not shared, and start empty after a restart.
Entries leave only when they expire or when the cache is full.

The response cache is what limits the cost of the external model API, which charges for each call. 
Its key covers everything that decides the answer: the model and prompt version, the content of the menu, the preferences of the user
and the items they liked before. A request with the same key is answered from memory for 10 minutes, after which the
model is asked again, so that suggestions stay varied. Only successful answers are stored, so a failed call can be
retried. Order proposals are not cached, as customers rarely write the same request twice.

The menu cache keeps each menu for 5 minutes. No event invalidates it, so a suggestion may be based on a menu that is
up to 5 minutes old.

Order views exist because of the CQRS pattern applied to orders, where everything is driven by events: the state of an
order is only stored as a sequence of events, so a query would otherwise have to rebuild every order it involves from
scratch. To avoid this, the system keeps a view of each order, which is updated at every new event. Unlike a generic
cache, a view has no expiry and needs no invalidation: it is changed by the same events that change the order, and it
can always be rebuilt from the log.

The next candidate for a cache would be the catalogue in `restaurant-service`, as it is read often, changes rarely and
tolerates being slightly stale.

## Load balancing

Load balancing between replicas is performed by the platform. Callers address a service by its name, and the platform
dynamically assigns incoming API calls to its replicas, taking into account only those that are ready. As replicas are
added, removed or replaced, the assignment follows with no change on the side of the callers.

| Where                        | How                                                                                    | Why                                                    |
|------------------------------|----------------------------------------------------------------------------------------|--------------------------------------------------------|
| Across replicas of a service | The platform dynamically assigns API calls to the replicas that are ready              | Replicas are interchangeable, so no affinity is needed |
| Across topics                | Each topic has its own consumer                                                        | A busy topic does not slow down the others             |
| Over time                    | The broker buffers events, and the consumer takes them at its own pace                 | A burst of events does not overwhelm the consumer      |

### Autoscaling

Load balancing is paired with autoscaling, which follows the bursty pattern of meals (`NFR1`). Autoscaling is also
performed by the platform, which monitors the CPU usage of each service and adjusts the number of its replicas with no
human intervention. The gateway and the user, restaurant and order services go from 1 to 4 replicas, targeting 60% of
CPU usage. Scaling out is fast, to absorb a peak as it begins, while scaling in removes one replica at a time, to avoid
oscillations.

Autoscaling is safe on these services because they are stateless: a new replica is immediately able to serve any
request.

## Network partitioning

The effects of a partition depend on where it occurs.

| Partition                    | Behaviour                                                                                                                                | Why                                                       |
|------------------------------|------------------------------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------|
| Client and gateway           | The client cannot use the system. Its cart is safe, and any command whose answer was lost may have been applied                          | The client has no offline mode for server operations      |
| Gateway and one service      | Requests to that service fail after the timeout. Other services keep answering                                                           | Partial availability: the failure stays in its context    |
| Service and its database     | That service refuses commands and queries, and leaves rotation                                                                           | Consistency is preferred to availability                  |
| Service and broker           | Writes succeed, but events are not published. `order-service` reports an error for a stored change, while `payment-service` only logs it | Notifications are not essential to the business operation |
| Replicas of the same service | No effect, as replicas do not talk to each other                                                                                         | Shared state lives in the database                        |

In CAP terms, each service is **CP**: it has a single database, and when that is unreachable it refuses to answer,
instead of returning stale data or accepting writes that could conflict. This is the right choice for orders and
payments, where a wrong answer costs more than a failed one.

The system as a whole behaves in a more available way, since each service fails on its own. A customer may be unable
to pay, and still browse the menus. The price is that states across services can diverge during a partition, and
nothing reconciles them (`NFR11`).

Lost answers are the most subtle case: a client that times out cannot tell whether its command was applied. Commands
are not idempotent, so repeating one blindly has an effect: a second "place order" creates another order, and a second
"advance" moves the order one step further. The client must read the state before retrying. Idempotency keys would
solve this on the server side, and are not part of the current design.
