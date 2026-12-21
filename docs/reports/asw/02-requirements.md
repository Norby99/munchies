# Requirements

Features and characteristics the system provides. The detailed user stories are in
[`docs/user-stories`](https://github.com/Norby99/munchies/blob/master/docs/user-stories/user-stories.md).

## Users

The application has two roles. One application serves both: the navigation and the actions change with the role of
the signed-in user.

- **Customer**: orders food from restaurants, books tables and follows their orders. Mostly on a phone.
- **Manager**: owns one or more restaurants and runs them day to day: menus, tables, orders, kitchen and deliveries.
  Mostly on a computer or a tablet at the restaurant.

## Functional requirements

| Role     | Feature                                                                                                     |
|----------|-------------------------------------------------------------------------------------------------------------|
| Any user | Register, verify the email, sign in and out, edit personal data, change password, delete the account        |
| Any user | Receive live notifications about own orders and bookings, with a history of those received in the session  |
| Customer | Search restaurants by name or address and browse their menus                                                |
| Customer | See where a restaurant delivers on a map: the delivery range and the preferred delivery zones               |
| Customer | Build an order and choose delivery, takeaway or, with an active table booking, service at the table          |
| Customer | Choose the day and a time slot the restaurant can meet; for delivery, share the position to get slots        |
| Customer | Pay an order; edit or discard it while it is still pending                                                  |
| Customer | Follow the status of an order live, and the driver's position on a map while the delivery is on its way     |
| Customer | Book a table (day, time, guests), list own bookings, move or cancel one                                     |
| Manager  | Create, edit and delete own restaurants, with opening hours                                                 |
| Manager  | Build menus: categories, items, prices, variations and availability rules                                   |
| Manager  | Configure the tables of a restaurant and see its bookings day by day                                        |
| Manager  | See incoming orders on a board grouped by status and move each one to its next step                         |
| Manager  | Set the restaurant's position, drivers, trip limits and delivery zones on a map                             |
| Manager  | Describe the kitchen (staff, stations, preparation times) and see its load during the day                   |
| Manager  | See where the driver of a delivery is                                                                       |

## Non-functional requirements

- **Usability**: the main tasks (ordering, booking, handling an order) are completed without help by a first-time
  user. Checked with the usability tests (see [Tests](06-tests.md)).
- **Accessibility**: WCAG 2.2 level AA: full keyboard navigation, visible focus, labels on every control, text
  alternatives, sufficient contrast in both themes, asynchronous updates announced to screen readers.
- **Responsiveness**: mobile-first layouts that work on phones, tablets and desktops.
- **Feedback**: every screen that loads data shows its loading, empty and error states, and the user is told when
  the connection is lost or the session has expired.
- **Live updates**: changes to orders and bookings reach the screens that show them without reloading the page and
  without polling.
- **Security**: authentication through an `HttpOnly` cookie set by the gateway, so the page never reads or stores the
  token; the UI hides what a role may not do, and the gateway enforces it anyway.
