# Deployment

Release, installation and start-up. The full guide, including the Kubernetes mode, is in the
[Distributed Systems report](../ds/07-deployment/deployment.md).

## Requirements

| Tool           | Version | Needed for                               |
|----------------|---------|------------------------------------------|
| Git            | Any     | Getting the sources                      |
| JDK            | 21      | Running Gradle and building Kotlin code  |
| Node.js, npm   | 24      | Building the Express services            |
| Docker         | Any     | Building images and running containers   |
| Docker Compose | V2      | Running the whole system on one machine  |

The frontend needs no local Node.js: its image builds it inside Docker.

## Running locally

From the root of the repository:

```bash
git clone https://github.com/Norby99/munchies.git
cd munchies
./gradlew composeUp
```

The command compiles all the modules, builds the images and starts the containers. The web application is then at
[https://localhost:5173](https://localhost:5173), with a certificate signed by a CA created on the machine: the browser
shows a warning until that CA is imported, as explained in the
[full guide](../ds/07-deployment/deployment.md#expected-outcome). A new user registers from the sign-in page, choosing to be a
customer or a manager.

To stop everything:

```bash
./gradlew composeDown
```

## Frontend image

The frontend is built in two stages, so the final image contains no Node.js:

1. a `node` stage installs the dependencies with `npm ci` and runs `vite build` (with the TypeScript check);
2. an `nginx` stage serves the static bundle on port 8080.

nginx does four things besides serving files:

- it proxies the API paths (`/users`, `/restaurants`, `/orders`, `/payments`, `/schedule`, `/reservations`) and the
  WebSocket path `/notifications` to the gateway, whose address comes from the `GATEWAY_URL` variable. The browser
  sees one origin, so the authentication cookie works with `SameSite=Lax` and no CORS is needed;
- it falls back to `index.html` for any other path, so a page of the SPA survives a reload;
- it serves everything over HTTPS, redirecting plain HTTP requests, and verifies the certificate of the gateway;
- it answers `GET /health`, used by Docker Compose and Kubernetes to know when the container is ready.

During development the Vite dev server proxies the same paths, so the code is identical in both setups.

## Release

Releases are automated by the CI pipeline: semantic-release computes the version from the Conventional Commits, and
the images of the backend services are published to Docker Hub with that version. The frontend image is not
published yet: it is built from the sources by Docker Compose. See the
[Software Process Engineering report](../spe/index.md) for the details.

<!-- TODO: add frontend-service to scripts/publish/docker.sh if the frontend image should be released too. -->

