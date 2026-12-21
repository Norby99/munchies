# Design

Design of the system architecture and of the user interfaces.

## User-centred design

The interface was designed starting from its two kinds of users and the few tasks each of them repeats most often.
For each role we wrote personas and scenarios, drew the flows of the main tasks, and derived from them the pages, the
navigation and what each screen shows first. The user stories in
[`docs/user-stories`](https://github.com/Norby99/munchies/blob/master/docs/user-stories/user-stories.md) were the
starting point; the usability tests (see [Tests](06-tests.md)) checked the result with real users.

### Personas

<!-- TODO: review the personas below and adapt them to the people you had in mind. -->

**Giulia, 24, university student (customer).** Lives with two flatmates in Bologna and orders dinner two or three
times a week, always from her phone, often while doing something else. She wants to know straight away whether a
restaurant delivers to her and when the food will arrive. She is frustrated by orders that arrive an hour late and by
apps that ask for the same data every time.

**Marco, 45, owner of a pizzeria (manager).** Runs a pizzeria with six staff and two drivers. He updates the menu and
checks the orders from a computer in the back office and from a tablet in the kitchen, in the middle of the evening
rush. He is not a technical user: he needs to see at a glance which orders are waiting and to move them on with one
click. He is frustrated by orders accepted when the kitchen is already full.

### Scenarios

**Dinner at home.** It is 19:00 and Giulia is still at the library. She opens Munchies on her phone, searches for a
pizzeria, checks on the map that her flat is inside its delivery area, and orders two pizzas for 20:30. She pays,
then a notification tells her when the order is being prepared and when it is on its way, and she follows the driver
on the map.

**A table for Saturday.** Giulia wants to celebrate a birthday with three friends. She books a table for four on
Saturday at 20:00; on Friday the plans change and she moves the booking to Sunday from her list of reservations.

**Evening rush.** It is Friday night and Marco keeps the order board open on the kitchen tablet. A toast tells him a
new order has arrived and has been paid; the board refreshes by itself. When the pizzas are out of the oven he moves
the order to "Ready", then to "On the way" when the driver leaves.

**Getting ready for delivery.** Before opening deliveries, Marco places the pizzeria on the map, sets his two drivers
and how far a trip may go, and draws the neighbourhoods whose orders can share a driver. Customers see the delivery
range and those preferred zones on their map.

### Task flows

Ordering with delivery, the main customer task:

```mermaid
flowchart TD
    A[Search a restaurant] --> B[Restaurant page: menu]
    B -->|optional| M[Delivery area map]
    B --> C[Add items to the bag]
    C --> D[Checkout: choose delivery]
    D --> E[Share the position]
    E --> F{Inside the delivery range?}
    F -->|No| G[Message and map: takeaway is still possible]
    G --> D
    F -->|Yes| H[Choose day and time slot]
    H --> I[Book the order]
    I --> J[Order page: pay]
    J --> K[Follow the status live]
    K --> L[Track the driver on the map]
```

Handling an order, the main manager task:

```mermaid
flowchart LR
    N[Toast: new order] --> O[Order board]
    O --> P[Pending] -->|Move to preparing| Q[Preparing]
    Q -->|Move to ready| R[Ready]
    R -->|Delivery| S[On the way] --> T[Completed]
    R -->|Takeaway or table| T
```

## Information architecture

One application serves both roles: the same shell, with navigation items chosen by role. After signing in, customers
land on the restaurant search and managers on their restaurants. Route guards keep each role inside its own pages
(the gateway enforces the same rules on every request).

```mermaid
flowchart TD
    Login[Sign in / Register / Verify email]
    Login --> Customer
    Login --> Manager
    subgraph Customer
        CR[Restaurants: search] --> CD[Restaurant page] --> CC[Checkout]
        CD --> CA[Delivery area map]
        CO[My orders] --> COD[Order detail and tracking]
        CB[Reservations]
        CAcc[Account]
    end
    subgraph Manager
        MR[Restaurants] --> MM[Menu builder]
        MR --> MD[Delivery: position, drivers, zones]
        MR --> MK[Kitchen]
        MO[Orders board]
        MB[Reservations by day]
        MAcc[Account]
    end
```

The top-level navigation has four or five items per role:

| Customer    | Manager      |
|-------------|--------------|
| Restaurants | Restaurants  |
| My orders   | Orders       |
| Reservations| Reservations |
| Account     | Menus        |
|             | Account      |

## User interface

<!--
TODO: screenshots of the main screens on phone and desktop (restaurant search, restaurant page, checkout, order
detail, order board, delivery map editor). Put the images in docs/reports/asw/images/ and embed them here:
![Checkout on a phone](images/checkout-mobile.png)
-->

Every screen that loads data goes through the same four states, rendered by one component (`StateBlock`): loading
(a skeleton of the content), error (with a retry button), empty (with the action that fills it) and ready. Two more
states are app-wide: a banner when the device goes offline, and a dialog when the session expires, which keeps the
bag and brings the user back to the same page after signing in again.

### Responsive design

Layouts are mobile-first: the base styles target phones and the `md`, `lg` and `xl` breakpoints add columns on larger
screens. The main differences between a phone and a desktop are:

- **Navigation**: on phones the header links are replaced by a bottom tab bar, one tab per item with icon and label,
  56 px tall to meet the WCAG 2.2 target size, and padded for the home indicator of notched devices.
- **Dense screens**: the menu builder shows its three columns (menus, selected menu, selected item) side by side from
  the `xl` breakpoint and stacks them below; the order board shows its status columns one per row on phones, two
  side by side on tablets and all four on large screens.
- **Maps**: they keep a fixed height and do not capture the scroll wheel, so the page can still be scrolled past them.

### Accessibility

The target is WCAG 2.2 level AA. The main design choices:

- **Semantic HTML first**: landmarks (`header`, `nav`, `main`), headings in order, real buttons and links, and a
  "Skip to content" link. ARIA is added only where HTML has no equivalent.
- **Accessible components**: dialogs, menus, tabs and selects come from Reka UI (through shadcn-vue), which handles
  focus trapping, focus return and keyboard interaction; every dialog has a title and a description.
- **Forms**: every control has a visible label; errors are shown next to the field they concern.
- **Asynchronous updates**: toasts are announced by a polite live region that exists from page load; a toast pauses
  its timer while hovered or focused (WCAG 2.2.1 Timing Adjustable), and what it says is also on the page it links to.
- **Colour is never the only cue**: order statuses have a label besides their colour; on the customer's map the
  delivery range is a solid line and the preferred zones are dashed, with a legend and a text description in the
  dialog.
- **Contrast**: every pair of theme colours (text on background, status colours on their tint) is checked for AA
  contrast in both the light and the dark theme.

### Visual design and theming

The look is defined by theme tokens, CSS variables such as `--background`, `--foreground`, `--primary` and
`--muted-foreground`, with a light and a dark set. Components use only semantic classes (`bg-primary`,
`text-muted-foreground`), never raw colours, so changing the theme means changing the tokens.

- **Status colours** (`success`, `warning`, `info`, `destructive`) are tokens too, used as text on a light tint of
  themselves.
- **Dark mode** follows the operating system or the user's choice in the account menu; an inline script applies it
  before the first paint, so a dark-mode user never sees a light flash.
- **Typography** uses one family, Archivo, in several weights.

## Architecture

The web application is a SPA that talks only to the API gateway, through two channels on the same origin:

- **REST over HTTP** for every request and response: account, restaurants, menus, orders, payments, bookings and
  scheduling;
- **one WebSocket** (Socket.io), only to receive live notifications, authenticated by the gateway with the session
  cookie and proxied to `notification-service`.

```mermaid
flowchart LR
    Browser[Browser: Vue SPA] -->|static files| Web[nginx: frontend-service]
    Browser -->|REST /users, /restaurants, /orders, ...| Web
    Browser -->|WebSocket /notifications| Web
    Web -->|proxy| GW[gateway-service]
    GW --> Services[Backend microservices]
    GW --> Notif[notification-service]
```

Serving the SPA and proxying the API from the same origin keeps the authentication cookie working with
`SameSite=Lax` and removes the need for CORS on the gateway.

Inside the SPA the code is split by responsibility:

| Folder         | Holds                                                                                    |
|----------------|------------------------------------------------------------------------------------------|
| `views/`       | One component per route; may use stores and the API                                     |
| `components/`  | Reusable components (props in, events out); `components/ui/` holds the shadcn-vue parts |
| `composables/` | Reusable stateful logic (`useDeliveryArea`, `useLiveUpdates`, `useTheme`, ...)           |
| `stores/`      | Pinia stores for state shared across views: session, bag, live notifications, ...       |
| `api/`         | The only place that performs HTTP calls, one module per backend area                     |
| `utils/`       | Pure functions: money, time, order statuses, delivery zones, ...                         |
