# Conclusions

Munchies offers one web application for both of its users: customers order, book and follow their orders from a
phone, and managers run their restaurants from a computer or a tablet. The interface was designed around the main
tasks of each role, is responsive from phones to desktops and targets WCAG 2.2 level AA.

The main choices that shaped the frontend:

- **One application, navigation by role**: one shell and one codebase, with each role seeing only its own pages.
- **The gateway as the only backend**: one origin for REST and the WebSocket, cookie authentication the page cannot
  read, and no CORS.
- **Live updates without polling**: notifications refresh the screens that show the changed data, and a toast tells
  the user only about what they did not do themselves.
- **Tailwind CSS and shadcn-vue instead of SCSS**: accessible components and theme tokens shared by the whole team,
  with a light and a dark theme.

## What the tests taught us

<!-- TODO: the main lessons from the usability tests and the changes they led to (see Tests). -->

## Future work

- **Releasing the frontend image** with the backend ones, so the whole system can be deployed from published images.
- **Automated frontend tests**: unit tests for composables and utilities, component tests with the API mocked, and
  automated accessibility checks (axe) alongside the manual ones.
- **Notification inbox**: notifications live only for the session; a server-side inbox would keep those received
  while the user was away.
- **Localisation**: the interface is in English only; Italian would suit the first users.

<!-- TODO: add or remove items according to what the team plans. -->

## References

- W3C, [Web Content Accessibility Guidelines (WCAG) 2.2](https://www.w3.org/TR/WCAG22/), 2023.
- J. R. Lewis, B. S. Utesch, D. E. Maher, "UMUX-LITE: when there's no time for the SUS", _Proceedings of CHI 2013_,
  ACM, 2013.
- [Vue.js documentation](https://vuejs.org/guide/introduction.html).
- [shadcn-vue](https://www.shadcn-vue.com/) and [Reka UI](https://reka-ui.com/) documentation.
- [Tailwind CSS documentation](https://tailwindcss.com/docs).
- [Leaflet](https://leafletjs.com/) and [OpenStreetMap](https://www.openstreetmap.org/copyright).
