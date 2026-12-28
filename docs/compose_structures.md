# Docker Compose Structure and Usage

## Directory Structure

All Docker Compose files are located in the `/config` directory. The structure is organized as follows:

- `/config/kafka`: Configuration for the Kafka cluster.
- `/config/mailpit`: Inbox that collects the emails of the system (see [Email](email.md)).
- `/config/mongodb`: Configuration for MongoDB.
- `/config/service`: Configuration that manages all the individual microservices.
- `/config/tls`: Image that creates the local TLS certificates of the frontend and the gateway (see [HTTPS](https.md)).

*Note: If you need to add a new service, please follow the conventions and examples set by the existing services.*

## Usage Commands

### Start Services

To start the services:

```bash
./gradlew composeUp
```

The application is then at `https://localhost:5173`, and the API at `https://localhost:8086`. See [HTTPS](https.md) to
make your browser trust their certificates. The emails the system sends are at `http://localhost:8025` (see
[Email](email.md)).

### Stop Services

To stop the running services:

```bash
./gradlew composeDown
```

### Restart Only the Frontend

To rebuild and restart only `frontend-service` after a frontend change, without restarting the rest of the stack:

```bash
./gradlew composeRestartFrontend
```

The rest of the stack must already be running (`./gradlew composeUp`). The task rebuilds the frontend image, which
compiles the Vue application itself, recreates only the `munchies-frontend-service` container (other services,
including the gateway, are left untouched) and returns once its healthcheck passes. It uses the same compose files
and project name as `composeUp`, so a later `composeDown` stops it together with everything else.

### Delete Volumes

To delete the volumes associated with the services:

```bash
./gradlew composeDown -Preset
```

This also deletes the local CA: the next start creates a new one, to be imported in the browser again.

## Logging and Debugging

### Service Logs

To view the standard Docker logs for a specific service:

```bash
docker logs munchies-[service-name]
```

### Database Logs

To show the collections of a specific service's database:

```bash
./gradlew composeShowDb -Pservice=[service-name]
```

### Specific Collection Logs

To view the database logs or content for a single, specific collection:

```bash
./gradlew composeShowDb -Pservice=[service-name] -Pcollection=[collection-name]
```

# FAQ

## composeUp hangs indefinitely

This is because some services do not pass the health check.
It might happen if:

- The service does not expose any API port -> Just remove the port mapping from the `docker-compose.yml`
- The service stops running -> In this case you have to debug the service or just don't use it in the compose file.
