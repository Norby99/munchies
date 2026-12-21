# Code

Only the relevant aspects. The snippets are shortened; the full code is in `frontend-service/src`.

## Communication with the gateway

Every HTTP call goes through one Axios instance in `api/client.ts`. It sends the session cookie on every request,
turns the gateway's error envelope `{ result, code }` into a typed `ApiError`, and reports a `401` in one place, which
opens the "session expired" dialog from any screen.

```ts
export const http: AxiosInstance = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? '',
  withCredentials: true,
  headers: { 'Content-Type': 'application/json' },
})

http.interceptors.response.use(
  (response) => response,
  (error: AxiosError<ApiEnvelope<string>>) => {
    const code = error.response?.data?.code ?? error.response?.status ?? 0
    const message = error.response?.data?.result ?? error.message
    if (code === 401) unauthorizedHandler?.()
    return Promise.reject(new ApiError(message, code))
  },
)
```

The session cookie is `HttpOnly`: the page never reads the token, so a script injected into the page could not steal
it. The only session data kept on the client are the user id and role, rebuilt on reload by asking the gateway.

The modules in `api/` mirror the backend contracts by hand instead of importing the Kotlin `-shared` packages: the
browser receives the gateway's envelope, not the services' responses, and the Kotlin/JS runtime would weigh on the
bundle. Views and stores call these modules and never Axios directly.

## Role-based navigation

One global guard in `router/index.ts` handles authentication and roles. A route can be public (sign in, register),
require a session, or require a role; on a reload the session is rebuilt once before deciding.

```ts
router.beforeEach(async (to) => {
  const session = useSessionStore()
  if (to.meta.public) return session.isAuthenticated ? homeFor(session.role) : true

  if (!session.isAuthenticated && !hydrationAttempted) {
    hydrationAttempted = true
    await session.hydrate()
  }
  if (!session.isAuthenticated) {
    session.returnTo = to.fullPath
    return { name: 'login' }
  }
  if (to.meta.role && session.role !== to.meta.role) return homeFor(session.role)
  return true
})
```

The guard improves the experience, not security: the gateway checks the role on every request anyway. The navigation
items for each role come from one composable, shared by the desktop header and the mobile tab bar.

## Live notifications

The application opens one Socket.io connection after sign-in and closes it on sign-out (`api/live.ts`,
`stores/live.ts`). It only receives: anything the user does in response goes through REST.

```ts
const socket = io({
  path: '/notifications',
  transports: ['websocket'],
  withCredentials: true,
  reconnection: true,
  reconnectionDelay: 1_000,
  reconnectionDelayMax: 30_000,
  randomizationFactor: 0.5,
})
```

Each notification does two things:

- **it refreshes the screens that show its data.** A screen subscribes with `useLiveUpdates(concerns, refresh)`, and
  bursts are coalesced into one refresh. After a reconnection every subscribed screen refreshes, because the server
  keeps no backlog of what was missed;
- **it may raise a toast**, only for what the user did not do themselves: a customer hears about their order moving
  on, a manager about new and paid orders, cancellations and bookings. The header bell lists the toasts received since
  the app was opened.

The application never polls for events. The one exception is the driver's position during a delivery: it is state
the user is looking at, not an event, so the tracking map re-reads it every few seconds, only while the page is
visible and the delivery is on its way.

## Delivery maps

Both maps use Leaflet directly.

- **Manager's zone editor** (`MapZoneEditor.vue`): the manager places the restaurant and draws the delivery zones as
  polygons with Leaflet-Geoman. Each zone keeps its own colour and name, because these are what the manager edits.
- **Customer's delivery area** (`DeliveryAreaMap.vue`): a circle shows how far the restaurant delivers, and the
  manager's zones appear dashed as preferred areas. The customer does not care how the manager split the area, so
  zones that touch or overlap are merged into one shape (`utils/preferredZones.ts`):

```ts
const polygons = valid.map(toPolygon)
const merged = polygonClipping.union(polygons[0], ...polygons.slice(1))

return merged.map((piece) => ({
  rings: toRings(piece),
  // A zone belongs to this piece if adding it to the piece still gives a single shape.
  zoneNames: valid
    .filter((_, i) => polygonClipping.union(piece, polygons[i]).length === 1)
    .map((z) => z.name),
}))
```

The checkout uses the same map: when the customer's address is outside the delivery range, the scheduler says so and
the page shows the map with the customer's position, instead of a misleading "no times left".
