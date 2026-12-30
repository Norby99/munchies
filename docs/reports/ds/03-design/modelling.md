# Modelling

## Domain entities

| Entity            | Kind         | Owner                       | Description                                                      |
|-------------------|--------------|-----------------------------|------------------------------------------------------------------|
| User              | Aggregate    | `user-service`              | Identity and profile: username, email, role, verification status |
| User Credentials  | Entity       | `user-service`              | Password hash and salt, failed attempts, lock expiry             |
| Restaurant        | Aggregate    | `restaurant-service`        | Details of an establishment, and the manager owning it           |
| Menu              | Aggregate    | `restaurant-service`        | Named listing with a validity, containing categories             |
| Category          | Entity       | `restaurant-service`        | Group of items inside a menu, with its variations                |
| Menu Item         | Entity       | `restaurant-service`        | Orderable dish with a price, a validity and its variations       |
| Variation         | Value object | `restaurant-service`        | Priced customization option                                      |
| Order             | Aggregate    | `order-service`             | Delivery, takeaway or dine-in request, with its items and status |
| Order Item        | Value object | `order-service`             | Reference to a menu item, and its quantity                       |
| Payment           | Aggregate    | `payment-service`           | Amount, currency, method and final status of an attempt          |
| Table Reservation | Aggregate    | `table-reservation-service` | Booking of a table for a time slot: guests, table and status     |
| Suggestion Record | Aggregate    | `suggestion-service`        | One suggestion request, its outcome and the feedback on it       |
| Feedback          | Value object | `suggestion-service`        | Acceptance, rejection or rating of a suggestion or of one item   |
| Order Proposal    | Aggregate    | `suggestion-service`        | Orders proposed to a customer, placed only once confirmed        |
| Proposed Order    | Value object | `suggestion-service`        | Dishes proposed for one restaurant, and what became of them      |
| Booking           | Aggregate    | `scheduler-service`         | Time slot reserved for an order, taking up kitchen capacity      |
| Trip              | Aggregate    | `scheduler-service`         | Deliveries of one slot that a driver makes together              |

Aggregates are the unit of consistency: each one is changed atomically, and only through its root.

There is one diagram per service. Classes marked with the name of another service belong to it, and only their id is
used here.

### `user-service`

```mermaid
classDiagram
    class User {
        id
        username
        email
        role
    }
    class UserCredentials {
        passwordHash
        salt
        loginAttempts
        lockedUntil
    }

    User "1" -- "1" UserCredentials
```

### `restaurant-service`

```mermaid
classDiagram
    class Restaurant {
        id
        managerId
        details
    }
    class Menu {
        id
        restaurantId
        name
        validity
    }
    class Category {
        id
        name
    }
    class MenuItem {
        id
        details
        price
        validity
    }
    class User {
        <<user-service>>
        id
    }

    Menu "1" *-- "*" Category
    Category "1" *-- "*" MenuItem
    Restaurant "1" -- "*" Menu: restaurantId
    User "1" ..> "*" Restaurant: managerId
```

### `order-service`

```mermaid
classDiagram
    class Order {
        <<abstract>>
        id
        restaurantId
        customerId
        status
        payed
    }
    class DeliveryOrder {
        address
        bellName
        phone
        deliveryTime
    }
    class TakeawayOrder {
        pickupTime
        customerName
    }
    class DineInOrder {
        tableNumber
        guests
    }
    class OrderItem {
        menuItemId
        quantity
    }
    class User {
        <<user-service>>
        id
    }
    class Restaurant {
        <<restaurant-service>>
        id
    }
    class MenuItem {
        <<restaurant-service>>
        id
    }

    Order <|-- DeliveryOrder
    Order <|-- TakeawayOrder
    Order <|-- DineInOrder
    Order "1" *-- "1..*" OrderItem
    User "1" ..> "*" Order: customerId
    Restaurant "1" ..> "*" Order: restaurantId
    MenuItem "1" ..> "*" OrderItem: menuItemId
```

### `payment-service`

```mermaid
classDiagram
    class Payment {
        id
        orderId
        amount
        currency
        method
        status
    }
    class Order {
        <<order-service>>
        id
    }

    Order "1" ..> "*" Payment: orderId
```

### `table-reservation-service`

```mermaid
classDiagram
    class TableReservation {
        id
        start
        guests
        status
    }
    class User {
        <<user-service>>
        id
    }
    class Restaurant {
        <<restaurant-service>>
        id
    }

    User "1" ..> "*" TableReservation: customerId
    Restaurant "1" ..> "*" TableReservation: restaurantId
```

### `scheduler-service`

```mermaid
classDiagram
    class Booking {
        id
        slotStart
        weight
        status
    }
    class Trip {
        id
        slotStart
        stops
        totalKm
    }
    class User {
        <<user-service>>
        id
    }
    class Restaurant {
        <<restaurant-service>>
        id
    }
    class Order {
        <<order-service>>
        id
    }

    Trip "0..1" -- "1..*" Booking
    User "1" ..> "*" Booking: customerId
    Order "1" ..> "0..1" Booking: orderId
    Restaurant "1" ..> "*" Booking: restaurantId
    Restaurant "1" ..> "*" Trip: restaurantId
```

### `suggestion-service`

```mermaid
classDiagram
    class SuggestionRecord {
        id
        preferences
        outcome
        feedback
    }
    class OrderProposal {
        id
        request
        status
        expiresAt
    }
    class User {
        <<user-service>>
        id
    }
    class Restaurant {
        <<restaurant-service>>
        id
    }
    class Order {
        <<order-service>>
        id
    }

    User "1" ..> "*" SuggestionRecord: userId
    Restaurant "1" ..> "*" SuggestionRecord: restaurantId
    User "1" ..> "*" OrderProposal: userId
    Restaurant "1..*" <.. "*" OrderProposal: restaurantId
    Order "0..*" <.. "0..1" OrderProposal: orderId
```

Solid lines stay inside a service. Dashed lines cross a service boundary, and are therefore plain identifiers rather
than references: no foreign key exists across services, and nothing guarantees that the identified entity still exists.

## Mapping to infrastructural components

| Domain concept        | Lives on                                            | For how long                                                           |
|-----------------------|-----------------------------------------------------|------------------------------------------------------------------------|
| Users and credentials | Database of `user-service`                          | Until the account is deleted                                           |
| Restaurants and menus | Database of `restaurant-service`                    | Until the manager deletes them                                         |
| Order events          | Database of `order-service`, as the source of truth | Forever: the log is append-only                                        |
| Order views           | Database of `order-service`, as a derived copy      | Always rebuildable from the events                                     |
| Payments              | Database of `payment-service`                       | Forever, whatever the outcome                                          |
| Table reservations    | Database of `table-reservation-service`             | Forever, also once canceled                                            |
| Suggestion records    | Database of `suggestion-service`                    | Forever                                                                |
| Order proposals       | Database of `suggestion-service`                    | Forever, but confirmable for 30 minutes only                           |
| Bookings and trips    | Memory of `scheduler-service`                       | Until the service restarts                                             |
| Integration events    | Broker                                              | Until the retention of the broker expires                              |
| Session               | Token stored in the browser as a cookie             | At most 7 days                                                         |
| Cart being composed   | Browser storage                                     | Until the order is placed, so that an expired session does not lose it |

Business rules run on the server only. The client holds no authoritative state: it only renders what services return.

## Domain events

Two families of events exist, and they have different purposes.

**Internal events** are the source of truth of an order. They are stored in its log, and never leave `order-service`.

| Event                 | Raised when                            | Changes                           |
|-----------------------|----------------------------------------|-----------------------------------|
| `OrderPlaced`         | A customer places an order             | Creates the order, in `PENDING`   |
| `OrderStatusAdvanced` | The order moves to the next status     | Status                            |
| `OrderCancelled`      | A pending order is cancelled           | Status, which becomes `CANCELLED` |
| `OrderPaid`           | The order is marked as paid            | Paid flag                         |
| `OrderItemsUpdated`   | The items of the order change          | Items                             |
| `DeliveryInfoUpdated` | The details of a delivery order change | Delivery information              |
| `TakeawayInfoUpdated` | The details of a takeaway order change | Takeaway information              |

**Integration events** are published on the broker, with one topic per event, for `notification-service`.

| Event                                  | Producer                    | Raised when                  | Payload                                                                      |
|----------------------------------------|-----------------------------|------------------------------|------------------------------------------------------------------------------|
| `UserEmailConfirmationNotification`    | `user-service`              | A verification key is issued | User id, confirmation key, email address                                     |
| `PaymentSuccessNotification`           | `payment-service`           | A payment has completed      | Payment id, order id, amount, currency                                       |
| `OrderStatusChangedNotification`       | `order-service`             | An order has changed status  | Order id, restaurant id, customer id, new status                             |
| `TableReservationAcceptedNotification` | `table-reservation-service` | A table has been booked      | Reservation id, restaurant id, customer id, start, end, guests, table number |
| `TableReservationModifiedNotification` | `table-reservation-service` | A reservation has changed    | Same, after the change                                                       |
| `TableReservationCanceledNotification` | `table-reservation-service` | A reservation is canceled    | Same as accepted                                                             |

Keeping the two families separate means that the internal structure of an order can evolve freely, without affecting
consumers.

## Messages

| Kind    | Meaning                                               | Expects an answer | Examples                                                  |
|---------|-------------------------------------------------------|-------------------|-----------------------------------------------------------|
| Command | A request to change state, which can be refused       | Yes               | Place order, advance status, process payment, update menu |
| Query   | A request for data, with no side effects              | Yes               | Get order, list orders, get menu, get user                |
| Event   | A fact that already happened, which cannot be refused | No                | `OrderPlaced`, `PaymentSuccessNotification`               |

Commands and queries travel over REST, integration events travel through the broker.

## State of the system

The state of the system is the union of the states of the services, with no global view:

- accounts, credentials and verification status, in `user-service`;
- restaurants and catalogues, in `restaurant-service`;
- the event log of each order and its derived view, in `order-service`;
- payment attempts, in `payment-service`;
- table reservations, in `table-reservation-service`;
- suggestion records and order proposals, in `suggestion-service`;
- bookings and delivery trips, only in the memory of `scheduler-service`;
- undelivered events and consumer offsets, in the broker.
