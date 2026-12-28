# frontend-service

Guidance specific to `frontend-service`. The root `CLAUDE.md` still applies (language, documentation, commit and
testing rules); this file only adds what is specific to the frontend.

## Role

`frontend-service` is the single user interface of Munchies: a Vue.js Single Page Application (SPA) used both by
customers and by restaurant staff. It holds no business logic of its own: every business rule lives in the backend
microservices, and the frontend only presents their data, collects user input, and gives immediate feedback.

It talks to **`gateway-service` only**. It never calls `user-service`, `restaurant-service`, `order-service`,
`payment-service` or any other backend service directly, and it never touches Kafka or MongoDB.

The project is also the exam project of the "Applicazioni e Servizi Web" course (MEVN stack), so the frontend must
satisfy the course requirements listed in [Course requirements](#course-requirements) in addition to the
functional ones.

## Users and features

The gateway knows two roles (`AuthRole` in `commons`): `CUSTOMER` and `MANAGER`. The UI must adapt navigation and
available actions to the logged-in role, and guard routes accordingly (the gateway enforces authorization anyway;
the frontend guards exist for UX, not for security).

Features currently backed by gateway routes
(`gateway-service/src/main/ts/infrastructure/adapter/middleware/routes/`):

- **Account (any user)**: register, verify email, login, logout, view profile, update personal info, change
  password, delete account.
- **Customer**:
    - browse restaurants and their menus, categories and menu items;
    - place an order (delivery or takeaway), edit its items or its delivery/takeaway details, discard it;
    - book a table at a restaurant (day, arrival time, guests; the service picks the table), list own
      reservations, change or cancel one until it starts;
    - order to the table (dine-in) while holding an active reservation at that restaurant: checkout offers
      "At my table" and sends the reservation id to `POST /orders/place`, bypassing the scheduler;
    - ask the AI assistant for an order over one or more restaurants, then confirm or discard its proposal (see
      [The assistant](#the-assistant));
    - pay an order;
    - list own orders and follow the status of each one, updated live (see below);
    - follow the driver of a delivery that is on the way, on a map (`scheduler-service`);
    - see where a restaurant delivers, on a map (`components/DeliveryAreaDialog.vue`): a circle around it of
      half its km per trip, with the manager's delivery zones dashed as preferred areas, merged where they
      touch or overlap (they only group deliveries, they never limit the range) and a legend; the checkout opens it when the address is out
      of range.
- **Live notifications (both roles)**: the WebSocket described in
  [Communication with the gateway](#communication-with-the-gateway) (`api/live.ts`, `stores/live.ts`). Screens
  showing orders or reservations refresh when a notification concerns them (`composables/useLiveUpdates.ts`), and
  a toast (`components/LiveToasts.vue`) tells the user about what they did not do themselves: a customer about
  their order moving on, a manager about new and paid orders, cancellations and table bookings
  (`utils/liveNotifications.ts`). The header bell (`components/NotificationBell.vue`) lists the same toasts
  received since the app was opened, with an unread counter, so one that vanished is not lost. It is session-only
  on purpose (memory, cleared on reload and sign-out): there is no server-side inbox, the screens it links to stay
  the source of truth, and `notification-service` stays stateless.
- **Manager (restaurant staff)**:
    - create, update and delete own restaurants;
    - manage menus, categories and menu items;
    - configure each restaurant's tables (number and seats), which makes it bookable;
    - see a restaurant's reservations day by day (read-only: only the customer changes or cancels them);
    - see incoming orders and advance their status through the order lifecycle;
    - see where the driver of a delivery on the way is;
    - set each restaurant's position, drivers and delivery zones on a map (`views/ManagerDeliveryView.vue`).

Delivery scheduling (`scheduler-service`) is used by the checkout (time slots) and the manager's order board
(kitchen load, advancing orders). Do not add polling loops: data refreshes on navigation, on user action, and on
live notifications. See the `event-driven` skill for the backend side of the notifications.

**The one polling exception: the driver's position.** Notifications are events and start from the server (the
WebSocket above). The position of the driver is state that only matters while a user is looking at the tracking
area, so the UI asks for it: `composables/useDeliveryTracking.ts` re-reads
`GET /schedule/orders/{orderId}/tracking` every few seconds, only for a delivery that is `ON_THE_WAY`, only while
the page is visible, and stops once the driver has arrived. Do not copy this for anything that is an event (status
changes, payments): those wait for the WebSocket.

### The assistant

`views/AssistantView.vue` serves both `/assistant` (ask) and `/assistant/:proposalId` (the proposal and its confirmation).
The flow and what each state shows are in `docs/ui_specification.md` §5.7. Rules to keep when changing it:

- **Never resend a confirmation by itself, and never offer to resend an `UNKNOWN` order**: it may exist, and the customer
  would order twice. After an unclear answer, read the proposal again (`getProposal`).
- **Do not trust the model's text** for the status, the total or the budget: show the fields of the proposal.
- The request text, position and contact details stay out of the page's URL and of browser storage.
- `composables/useTimeSlots.ts` with `components/TimeSlotPicker.vue`, and the contact rules in `utils/contact.ts`, are
  shared with the checkout: a change there affects both.

When a feature needs data the gateway does not expose yet, the fix belongs in `gateway-service` (and the owning
service), not in a workaround in the frontend.

## Tech stack

| Concern             | Choice                                                                       |
|---------------------|------------------------------------------------------------------------------|
| Framework           | Vue 3, Single-File Components (`.vue`)                                       |
| Component style     | Composition API with `<script setup lang="ts">` (no Options API, no mixins)  |
| Language            | TypeScript, strict mode                                                      |
| Build / dev server  | Vite (`npm run dev`, `npm run build` to `dist/`, `npm run preview`)          |
| Routing             | Vue Router (`createWebHistory`), named routes, lazy-loaded views             |
| Global state        | Pinia, setup-store syntax (`defineStore('id', () => { ... })`)               |
| HTTP client         | Axios, wrapped in a single API module, always sending cookies (no `fetch`)   |
| API contracts       | Hand-written in `api/` and `types/`, mirroring the `-shared` Kotlin DTOs     |
| UI components       | shadcn-vue (components copied into `src/components/ui/`, built on Reka UI)   |
| Styling             | Tailwind CSS only (theme tokens as CSS variables); no SCSS, no Bootstrap     |
| Unit/component test | Vitest + Vue Test Utils (Vitest is already used by `gateway-service`)        |
| Packaging           | Docker image, see [Runtime and deployment](#runtime-and-deployment)          |

Do not add a different framework (React, Angular, Nuxt), a second state library, or a packaged Vue component library
(Vuetify, PrimeVue, Quasar, Element Plus, ...). UI components come from **shadcn-vue**, which is not a dependency
but a set of components whose source is copied into the project, so they stay ours to read, style and fix. See
[UI components (shadcn-vue)](#ui-components-shadcn-vue).

Note: shadcn/ui (ui.shadcn.com) is React-only. This project uses its Vue port, **shadcn-vue**
(www.shadcn-vue.com): use its docs, its CLI (`shadcn-vue`) and its `.vue` components, never React snippets
(`.tsx`, `className`, `asChild`, `lucide-react`).

## Project layout

Organize code by responsibility, keeping components small and focused:

```
src/
  main.ts            app bootstrap: createApp, Pinia, router, global styles
  App.vue            root layout (header / main / footer, <RouterView />)
  router/            route table, navigation guards (auth + role)
  views/             one component per route (page-level, may use stores and API)
  components/        reusable presentational components (props in, events out)
    ui/              shadcn-vue components, added with the CLI (one folder per component)
  lib/utils.ts       `cn()` helper used by shadcn-vue to merge Tailwind classes
  composables/       reusable stateful logic (useXxx functions)
  stores/            Pinia stores for state shared across views (session, cart, ...)
  api/               the only place that performs HTTP calls; one module per backend area
                     (user, restaurant, order, ...) plus a shared client
  types/             TypeScript types for API payloads and view models
  assets/index.css   Tailwind entry point, maps theme tokens to utilities (see "Styling")
  assets/theme.css   selects the active color preset from assets/themes/ (see "Styling")
scripts/shadcn-vue.sh  runs the shadcn-vue CLI in Docker (see "UI components")
```

Rules:

- **Components** use PascalCase file and tag names (`OrderCard.vue`, `<OrderCard />`), declare `defineProps<...>()`
  and `defineEmits<...>()` with TypeScript types, and never mutate props (one-way data flow: props down, events up).
- **Prefer props and events** for parent/child communication; use Pinia only for state that is genuinely shared
  across views (logged-in user, current order/cart). `provide`/`inject` is for configuration-like context (theme,
  locale), not a replacement for props or for a store.
- **Views and stores call the `api/` layer**, never Axios/`fetch` directly; components under `components/` should
  not call the API at all.
- Load data in `onMounted` or in route-level logic, and always model the loading, empty and error states in the UI.

## Communication with the gateway

The frontend has exactly two channels towards the backend, both terminated by `gateway-service`:

- **REST over HTTP (Axios)** for every request/response interaction: account, restaurants, menus, orders,
  payments, and any future feature (reservations, scheduling).
- **One WebSocket (Socket.io), only for receiving notifications.** The frontend opens it on the same origin (e.g.
  `wss://<origin>/notifications`); the gateway authenticates the upgrade request with the `authToken` cookie and
  proxies the connection to `notification-service` (which stays internal, with no exposed port), forwarding the
  user identity. Frames are relayed end to end: there is no REST step and no polling. The socket is read-only from
  the frontend's point of view; actions triggered by a notification go through the REST channel. Open it after
  login, close it on logout, and reconnect with backoff when it drops.

- All requests go to the gateway under a single base path, configured via environment (`GATEWAY_URL` in the
  container, a Vite env variable / dev proxy locally). Never hard-code service hosts or ports.
- Serve the SPA and proxy the API from the **same origin** (Vite dev-server proxy in development, the frontend
  container's web server in production). This keeps the auth cookie working with `SameSite=lax` and avoids CORS
  configuration on the gateway.
- **Authentication is cookie-based.** On login the gateway sets an `authToken` cookie that is `HttpOnly`, `Secure`,
  `SameSite=lax`, and it blanks the token in the response body. Consequences:
    - the frontend never reads, stores or forwards the JWT, and must never put it in `localStorage` /
      `sessionStorage` (XSS exposure);
    - every request must send credentials (`withCredentials: true` in Axios, `credentials: 'include'` with `fetch`);
    - keep only non-sensitive session info (user id, role) in the session store, taken from the login response or
      from the "get user" endpoint, and rebuild it on page reload by calling that endpoint;
    - treat a `401` from the gateway as "session expired": clear the session store and redirect to login.
- Errors from the gateway come in the same `{ result, code }` envelope as successes (`result` is the message); map
  them to user-friendly messages in one place in the `api/` layer (`api/client.ts`).

### Shared API contracts (`-shared` packages)

Unlike the Express.js services, the frontend does **not** import the Kotlin Multiplatform `-shared` packages. Paths,
request bodies and response types are written by hand in `api/` (one module per backend area) and `types/`, and
each module's header names the Kotlin DTOs it mirrors (e.g. `PlaceOrderRequest` in `order-shared`). This is a
deliberate choice:

- the frontend's contract is the **gateway's**, not the services': every response comes in the gateway's
  `{ result, code }` envelope, the gateway injects ids from the session and some routes exist only there (logout,
  the scheduler pass-through), so the services' parsers would not apply to what the browser receives;
- the Kotlin/JS bundles would add their runtime to the SPA bundle, and their classes (Kotlin enums, `toJson()`
  objects) would have to be converted anyway into plain objects for Vue's reactivity and the views;
- the Docker build of the frontend stays a plain `npm ci` + `vite build`, with no Gradle step or local tarballs.

The cost is that a contract change is not caught by the compiler: when a `-shared` DTO or a gateway route changes,
update the matching `api/` module and `types/` in the same change. Keep the Kotlin-specific quirks inside `api/`
(empty `customerId` / `managerId` fields the DTOs require, `payed` spelling, `ValidityDto` decoding), so views and
stores only see frontend-friendly types. `docs/ui_specification.md` lists every endpoint the UI uses.

## UI components (shadcn-vue)

Components come from shadcn-vue. The project skill `.claude/skills/shadcn-vue` (installed with
`npx skills add unovue/shadcn-vue`, pinned in the root `skills-lock.json`) covers the CLI, composition rules, forms,
theming and the MCP server: follow it whenever adding or changing UI.

- **Run the CLI through Docker, never on the host**: `scripts/shadcn-vue.sh <args>` (e.g.
  `scripts/shadcn-vue.sh add button card`, `scripts/shadcn-vue.sh info --json`) runs `npx shadcn-vue@latest` in a
  throwaway `node` container on a copy of `frontend-service/`, and copies back only the files the CLI created or
  changed (`src/`, `package.json`, `package-lock.json`, `components.json`). The host `node_modules` is never
  touched; the Docker build installs new dependencies with `npm ci`. The project context the skill tries to inject
  with a host `npx` call is therefore empty: use the script's `info` instead.
- **Dependencies are changed in a container too**, lockfile only, e.g.
  `docker run --rm -u "$(id -u):$(id -g)" -e HOME=/tmp -v "$PWD":/app -w /app node:24.0.0-alpine npm install --package-lock-only <pkg>`.
- **Use an existing component before writing a custom one**, and compose them (e.g. a form is `Field`/`FieldGroup`
  with inputs; an option set is a `ToggleGroup`; a dialog always has a `DialogTitle`). Use the built-in variants
  (`variant`, `size`) before adding custom classes.
- **The copied components are project code**: they may be edited, but keep changes minimal and deliberate, and
  re-check them with `npx shadcn-vue@latest add <component> --diff` before updating. Do not edit them only to
  restyle a single use: style the use site, or add a variant.
- **Accessibility comes from Reka UI** (focus management, keyboard handling, ARIA on dialogs, menus, tabs, ...):
  do not replace those components with hand-written markup, and keep labels, titles and descriptions they require.
- Feature components stay in `components/` and views in `views/`; they *use* `components/ui/`, which contains only
  generic, shadcn-vue-generated building blocks.

## Styling

Styling uses **Tailwind CSS only**, as required by shadcn-vue. SCSS and Bootstrap are not used.

- **Theme tokens are CSS variables** (shadcn-vue theming: `--background`, `--foreground`, `--primary`,
  `--muted-foreground`, `--radius`, ...), with a light (`:root`) and a dark (`.dark`) value each. The core tokens
  live in a preset under `src/assets/themes/` (`tomato`, `basil`, `ocean`, `mono`); `src/assets/theme.css` picks
  the active one with a single `@import` and documents what each token paints. Secondary tokens (ring, popover,
  sidebar, chart) are derived from the core ones in `index.css`. Change the look of the app by switching or
  editing a preset, not by overriding colors per component.
- **Use semantic utility classes** (`bg-primary`, `text-muted-foreground`, `border-border`), never raw palette
  values (`bg-blue-500`) or hard-coded colors; no manual `dark:` color overrides.
- **Layout with Tailwind utilities**: `flex`/`grid` with `gap-*` (not `space-x-*`/`space-y-*`), `size-*` for equal
  width and height, `cn()` for conditional classes instead of template string ternaries.
- **Mobile-first**: base classes target small screens; larger screens use the responsive prefixes (`md:`, `lg:`).
  If custom breakpoints are needed, define them once in the Tailwind theme.
- Avoid `<style>` blocks in SFCs; when one is truly needed (e.g. a complex animation), keep it scoped and use the
  theme variables.
- **Status colors** are theme tokens too (`success`, `warning`, `info`, besides `primary` and `destructive`), used
  as text on a light tint of themselves (`bg-success/12 text-success`); `OrderStatusBadge` maps order states to
  them. Every token pair is checked for WCAG AA contrast in both themes: keep it that way when retuning colors.
- **Dark mode**: the theme follows the system setting or the user's choice in the account menu
  (`composables/useTheme.ts`), applied as the `dark` class on `<html>`; an inline script in `index.html` applies it
  before the first paint.
- Icons come from `@lucide/vue` (the `iconLibrary` in `components.json`), imported with the `...Icon` suffix.

## Course requirements

The frontend is graded as part of the "Applicazioni e Servizi Web" exam, which requires:

- **User-Centered Design**: design starts from users (customer, restaurant staff), their goals and task flows;
  document personas, scenarios and the information architecture in the report.
- **Responsive design**: mobile-first layouts that work on phone, tablet and desktop; breakpoints defined once in
  the Tailwind theme.
- **Accessibility as a requirement**: target WCAG 2.2 AA. Use semantic HTML first, ARIA roles/attributes only where
  semantics are missing, visible focus, full keyboard navigation, labels on every form control, sufficient color
  contrast, text alternatives for images, and announce asynchronous updates (errors, notifications) with live
  regions.
- **CSS preprocessing/styling**: the course presents SCSS (and treats it as extra credit). This project deliberately
  uses Tailwind CSS with shadcn-vue instead (see [Styling](#styling)); the report must justify that choice
  (consistency and accessibility of a shared component base, theming through tokens) since SCSS will not be shown.
- **TypeScript** across the codebase.
- **Usability tests with real users** on the implemented UI; results and the changes they triggered go in the
  LaTeX report delivered with the repository.

When making UI decisions, record the reasoning (design and accessibility choices) so it can be reported and
discussed at the oral exam.

## Runtime and deployment

- The service is started by `config/service/docker-compose.yml` as `munchies-frontend-service`: built from this
  directory, it listens on port `8080` inside the container (mapped to `5173` on the host), reads `GATEWAY_URL` from
  the environment, depends on `gateway-service` being healthy, and must answer `GET /health` for its healthcheck.
- `LISTEN_SCHEME` selects how nginx listens: `http` (default of the image) or `https`, used by Compose and Kubernetes,
  with the certificate mounted in `/certs`. See `docs/https.md`.
- To try a frontend change in the full stack, run `./gradlew composeRestartFrontend` with the stack already up
  (`./gradlew composeUp`): it rebuilds this image and recreates only this container, leaving the gateway and the
  other services running. For fast iteration on the UI alone, `npm run dev` (hot reload on `localhost:5173`, API
  proxied to the gateway on `https://localhost:8086`) is quicker still.
- The production image serves the static `dist/` bundle produced by `vite build` and proxies API calls to
  `GATEWAY_URL`. Unknown paths must fall back to `index.html` so that history-mode routes survive a page reload.

## Testing

Follow the root testing pyramid, adapted to the frontend:

- **Unit tests** (Vitest): composables, stores, API-layer mapping, utility functions.
- **Component tests** (Vitest + Vue Test Utils): components and views rendered in isolation, with the `api/` layer
  mocked; cover loading/error/empty states and role-dependent rendering.
- **End-to-end**: system-wide behavior is covered by the Cucumber suite in `e2e-test/`; do not create a separate
  e2e framework here without discussing it first.
- Accessibility checks (e.g. automated axe checks in component tests) complement, but do not replace, manual
  keyboard/screen-reader testing and the usability tests with users.
