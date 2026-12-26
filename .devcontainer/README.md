# Munchies Dev Container

This directory contains the [Dev Container](https://containers.dev/) configuration for developing the **Munchies** project in a reproducible environment with Java, Node.js, Python, Docker, and Kubernetes tooling pre-installed.

## Prerequisites

- **Docker** (Docker Desktop or Docker Engine running on your host)
- One of:
  - **VS Code** with the [Dev Containers](https://marketplace.visualstudio.com/items?itemName=ms-vscode-remote.remote-containers) extension
  - **[Dev Containers CLI](https://github.com/devcontainers/cli)** (`npm install -g @devcontainers/cli`)
  - **GitHub Codespaces**

## How to Open / Deploy

### Option 1: VS Code (Recommended)

1. Open the repository root in VS Code.
2. Open the Command Palette (`Ctrl+Shift+P` / `Cmd+Shift+P`).
3. Run **Dev Containers: Reopen in Container** (or click the prompt in the bottom-right corner if VS Code detects `.devcontainer/`).
4. Wait for the container image to build and the `postCreateCommand` to finish:
   ```bash
   sudo chown -R vscode:vscode /home/vscode/.gradle && npm ci && pip install --user -r requirements-docs.txt
   ```

To rebuild after modifying `devcontainer.json` or `Dockerfile`, run **Dev Containers: Rebuild Container**.

### Option 2: Dev Containers CLI

From the repository root:

```bash
# Build and start the dev container
devcontainer up --workspace-folder .

# Open a shell inside the container
devcontainer exec --workspace-folder . bash
```

To force a clean rebuild:

```bash
devcontainer up --workspace-folder . --remove-existing-container --build-no-cache
```

### Option 3: GitHub Codespaces

Open the repository on GitHub, click **Code → Codespaces → Create codespace on main**. Codespaces automatically uses `.devcontainer/devcontainer.json`.

## How to Close / Stop

### VS Code

1. Open the Command Palette (`Ctrl+Shift+P` / `Cmd+Shift+P`).
2. Run **Dev Containers: Reopen Folder Locally** (or simply close the VS Code window).
3. To also stop the running container, run **Docker: Stop** or stop it from Docker Desktop / `docker stop <container-name>`.

### Dev Containers CLI / Docker

The Dev Containers CLI doesn't have a built-in `stop` command, so use Docker directly:

```bash
# Find the running dev container
docker ps --filter "label=devcontainer.local_folder=$PWD"

# Stop the container (keeps the container and volumes)
docker stop <container-id>

# Remove the container (keeps the persistent Gradle cache volume)
docker rm -f <container-id>
```

### GitHub Codespaces

Open the Command Palette and run **Codespaces: Stop Current Codespace**, or stop it from the GitHub Codespaces dashboard.

## What's Included

- **Base image:** `mcr.microsoft.com/devcontainers/java:1-21-bookworm` (Java 21 on Debian Bookworm)
- **User:** `vscode`
- **Features:**
  - Node.js `24`
  - Python `3.12`
  - Docker-outside-of-Docker (with Docker Compose v2)
  - `kubectl`, `helm`, and `minikube` (latest)
- **Persistent volume:** `munchies-gradle-cache` mounted at `/home/vscode/.gradle`
- **Environment variables:**
  - `DOCKER_HOST=unix:///var/run/docker.sock`
  - `TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal`
  - Host gateway enabled via `--add-host=host.docker.internal:host-gateway`
- **Networking:** the container shares the host network (`--network=host`), so `localhost` reaches the ports published by `composeUp`. On Docker Desktop (macOS/Windows), host networking must be enabled in its settings
- **VS Code extensions:** Java Pack, Kotlin, Gradle, Vue (Volar), ESLint, EditorConfig, YAML, Docker

## Forwarded Ports

| Port | Service | Auto-Forward |
| ---- | ------- | ------------ |
| `5173` | `frontend-service` | Open browser |
| `8081` | `order-service` | Silent |
| `8082` | `user-service` | Silent |
| `8083` | `payment-service` | Silent |
| `8085` | `table-reservation-service` | Silent |
| `8086` | `gateway-service` | Silent |
| `8087` | `restaurant-service` | Silent |
| `8088` | `scheduler-service` | Silent |
| `8089` | `suggestion-service` | Silent |

## Notes & Troubleshooting

- **Docker / Testcontainers:** The container uses Docker-outside-of-Docker via the host's `/var/run/docker.sock`. Make sure Docker is running on the host before starting the container. `TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal` is preconfigured so Testcontainers can reach exposed ports.
- **Yarn APT repository:** The `Dockerfile` removes `/etc/apt/sources.list.d/yarn.list` from the base image to prevent `apt-get update` failures caused by a stale GPG key (`NO_PUBKEY 62D54FD4003F6525`) when installing dev container features.
- **Gradle cache permissions:** If you run into permission issues inside `~/.gradle`, the `postCreateCommand` automatically runs `sudo chown -R vscode:vscode /home/vscode/.gradle`. You can re-run that command manually if needed.
