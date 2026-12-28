# Frontend Service

The single user interface of Munchies: a Vue.js (Composition API) Single Page Application used by both customers
and restaurant staff. It talks to `gateway-service` only. UI components come from shadcn-vue and styling uses
Tailwind CSS. See [`CLAUDE.md`](CLAUDE.md) for the full conventions.

## Running

The container image builds the application and serves it with nginx, which forwards API calls to the gateway at
`GATEWAY_URL`. Both sides use HTTPS (see [HTTPS](../docs/https.md)). It is built by `./gradlew :frontend-service:dockerBuild`, and started by `./gradlew composeUp` or
`./gradlew deploy`.

After a change, `./gradlew composeRestartFrontend` rebuilds and restarts only this service in an already running
stack, leaving the gateway and the other services untouched.

For development with hot reload, use `npm install && npm run dev`, which serves the app on `http://localhost:5173`
and proxies API calls to `https://localhost:8086`.

| Script              | What it does                                    |
|---------------------|-------------------------------------------------|
| `npm run dev`       | development server with hot reload              |
| `npm run build`     | type-check and build the production bundle      |
| `npm run preview`   | serve the built bundle locally                  |
| `npm run typecheck` | type-check only                                 |

## Theming (colors)

Components never use raw colors: they use semantic Tailwind utilities (`bg-primary`, `text-muted-foreground`,
`border-border`, ...) generated from a small set of CSS variables called **tokens**. Changing the tokens changes
the look of the whole app, in both light and dark mode, without touching any component.

### Files

```
src/assets/
  theme.css          selects the active preset (the file to edit)
  themes/
    tomato.css       warm tomato red on an off-white ground (default)
    basil.css        herb green on cream
    ocean.css        cool teal-blue, cleaner "app-like" look
    mono.css         neutral black and white, a good base for a new palette
  index.css          Tailwind entry point: maps tokens to utilities and derives the secondary ones
```

### Switching preset

Change the single `@import` in `src/assets/theme.css`:

```css
@import "./themes/ocean.css";
```

With `npm run dev` running, Vite applies the change immediately.

### Creating a preset

1. Copy an existing preset, for example `themes/mono.css` to `themes/mine.css`.
2. Edit its values. Each preset defines the same tokens twice: in `:root` for light mode and in `.dark` for dark
   mode. The `dark` class is set on `<html>` by `src/composables/useTheme.ts`, following the system setting or
   the user's choice in the account menu.
3. Point the `@import` in `theme.css` at the new file.

### Tokens

| Token                                         | What it paints                                                |
|-----------------------------------------------|---------------------------------------------------------------|
| `--background` / `--foreground`               | page background and default text                              |
| `--card` / `--card-foreground`                | cards, dialogs, dropdowns (popovers follow the card)          |
| `--primary` / `--primary-foreground`          | main buttons, links, focus ring, active navigation items      |
| `--secondary` / `--secondary-foreground`      | secondary buttons                                             |
| `--muted` / `--muted-foreground`              | subtle surfaces, hints and secondary text                     |
| `--accent` / `--accent-foreground`            | hover and selected states (menus, list items)                 |
| `--destructive`, `--success`, `--warning`, `--info` | status colors (errors, order states, availability)      |
| `--border` / `--input`                        | dividers, outlines, form field borders                        |
| `--radius`                                    | base corner radius; every other radius scales from it         |

Status colors are shown as text on a light tint of themselves (e.g. `bg-success/12 text-success`), so they must
stay readable on `--background`.

The secondary tokens (`--ring`, `--popover*`, `--sidebar*`, `--chart-*`) are not defined in the presets: they are
derived from the core ones in `index.css` (for example `--ring` follows `--primary` and `--chart-2`, used by the
delivery zones on the maps, follows `--success`).

### Choosing values

Any CSS color syntax works (`#e4572e`, `rgb()`, `hsl()`, `oklch()`). The presets use `oklch(L C H)` because it is
easy to tune by hand:

- `L` is the lightness, from 0 (black) to 1 (white);
- `C` is the colorfulness, from 0 (gray) to about 0.3;
- `H` is the hue angle: about 30 red, 70 orange, 100 yellow, 150 green, 220 cyan, 260 blue, 300 purple,
  350 pink.

Because `L` is perceptual, changing only `H` and leaving `L` alone keeps the contrast roughly the same. That
makes it the quickest way to try a different brand color.

To tune values live, open the browser devtools, select `<html>`, edit the variables in the `:root` or `.dark`
rule, and copy the values you like back into the preset file.

### Accessibility

Every foreground and background pair must keep a WCAG 2.2 AA contrast of at least 4.5:1 in both modes (check
it, for example, with the devtools contrast picker). As a rule of thumb, a light theme needs a darker `--primary`
(`L` around 0.50 to 0.57) with light text on it, and a dark theme needs a lighter `--primary` (`L` around 0.70
to 0.75) with dark text on it. Only `tomato` has been checked so far; the other presets are starting points
with similar lightness values.
