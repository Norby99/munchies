# Technologies

Technologies adopted and the reasons behind each choice.

## Frontend

| Concern          | Choice                               | Why                                                                                     |
|------------------|--------------------------------------|-----------------------------------------------------------------------------------------|
| Framework        | Vue 3, Composition API               | The course framework; the Composition API groups logic by feature and reuses it in composables |
| Language         | TypeScript, strict mode              | API payloads and props are typed, so a contract change shows up as a compile error       |
| Build            | Vite                                 | Fast dev server with a proxy to the gateway; optimised static bundle for production      |
| Routing          | Vue Router (history mode)            | Named, lazy-loaded routes and one guard for authentication and roles                     |
| Global state     | Pinia (setup stores)                 | Official Vue store; the same Composition API syntax as the components                   |
| HTTP             | Axios                                | One instance with interceptors: cookies on every request, one place for errors and 401   |
| Live updates     | Socket.io client                     | Reconnection with backoff built in; the same library as `notification-service`         |
| UI components    | shadcn-vue on Reka UI                | Accessible components whose source lives in the project, so they can be read and adapted |
| Styling          | Tailwind CSS 4                       | Utility classes on top of theme tokens; see below                                       |
| Icons            | Lucide                               | One consistent icon set, imported per icon                                              |
| Maps             | Leaflet, Leaflet-Geoman, OpenStreetMap | Free maps with no API key; Geoman adds polygon drawing for the delivery zones          |
| Geometry         | polygon-clipping                     | Merges the delivery zones that touch into one area on the customer's map               |

### Tailwind CSS instead of SCSS

The course presents SCSS as the preprocessor for styling. We chose Tailwind CSS with shadcn-vue instead, for three
reasons:

- **A shared, accessible component base.** shadcn-vue gives dialogs, menus, forms and tabs that already handle focus
  and keyboard interaction (through Reka UI). It is built on Tailwind, so using it means using Tailwind.
- **Theming through tokens.** Colours, radius and fonts are CSS variables with a light and a dark set. Switching theme
  changes the variables, not the components, and contrast is checked once per token pair.
- **Consistency across the team.** Three people wrote the interface. With utility classes on shared tokens, spacing,
  colours and breakpoints come from one scale instead of each person's stylesheet, and the style of a component sits
  next to its markup.

What SCSS offers here is covered by CSS itself and by Tailwind: variables are CSS custom properties, nesting and
breakpoints come from Tailwind's variants, and the few global rules sit in one entry stylesheet.

## Backend

The stack differs from plain MEVN: MongoDB, Express and Node.js are there, but not every service is written in
Express. The project is shared with other exams, and its architecture was agreed with the teacher.

- **Express.js and TypeScript**: the API gateway, which is the only backend the web application talks to, and the
  payment, notification, scheduling and table booking services.
- **Kotlin and Micronaut**: the user, restaurant, order and suggestion services.
- **MongoDB**: one database per service that keeps state.
- **Kafka**: only to deliver events to `notification-service`, which pushes them to the browser over the WebSocket.

The design of the backend is covered by the [Distributed Systems](../ds/index.md) and
[Software Architecture and Platforms](../saap/index.md) reports.
