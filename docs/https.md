# HTTPS

Clients reach Munchies over HTTPS, both with Docker Compose and on Kubernetes. The two components a client connects to,
`frontend-service` and `gateway-service`, serve TLS with certificates signed by a local certificate authority (CA). The
calls behind the gateway stay on HTTP, inside the private network.

```mermaid
flowchart LR
    browser["Browser"] -->|HTTPS| fe["frontend-service<br/>(nginx)"]
    api["API clients, tests"] -->|HTTPS| gw["gateway-service"]
    fe -->|HTTPS| gw
    prom["Prometheus"] -->|HTTPS| gw
    gw -->|HTTP| svc["Other services"]
    svc -->|HTTP| svc
```

| Component          | Docker Compose           | Kubernetes                                                   | On plain HTTP                                 |
|--------------------|--------------------------|--------------------------------------------------------------|-----------------------------------------------|
| `frontend-service` | `https://localhost:5173` | port 8080 of the `Service`, reached with `port-forward`      | Redirects to HTTPS (temporary redirect, 307)  |
| `gateway-service`  | `https://localhost:8086` | port 8080 of the `Service`, the only one of type `NodePort`  | Refuses the connection                        |

The port numbers are the same as before HTTPS: only the scheme changed. TLS 1.2 and 1.3 are accepted.

## Trusting the local CA

The CA is created on each machine, so browsers and tools do not know it and show a warning until it is imported.

With Docker Compose, after `./gradlew composeUp`:

```bash
docker cp munchies-tls-certs:/certs/ca.crt munchies-ca.crt
```

On Kubernetes, after `./gradlew deploy`:

```bash
minikube kubectl -- -n frontend-service get secret frontend-service-tls \
  -o jsonpath='{.data.ca\.crt}' | base64 -d > munchies-ca.crt
```

The two environments have two different CAs. Then:

- **Browser:** import `munchies-ca.crt` among the trusted authorities, in the certificate settings.
- **curl:** `curl --cacert munchies-ca.crt https://localhost:8086/health`
- **Node.js:** set `NODE_EXTRA_CA_CERTS=munchies-ca.crt`.

Do not commit the file: it is only valid on the machine that created it.

## How the certificates are created

[`config/tls`](../config/tls) contains a small image with one script, `generate-certs`, that creates the CA and one
certificate for each service it receives as argument:

| File                    | Content                                                                              |
|-------------------------|--------------------------------------------------------------------------------------|
| `ca.crt`                | Certificate of the CA, what clients have to trust                                    |
| `<service>/tls.crt`     | Certificate of the service, valid for its name in Compose, its name in the cluster, and `localhost` |
| `<service>/tls.key`     | Private key, readable by root only                                                   |

- **No key is in the repository or in an image.** Certificates are created on the machine that runs the system, and
  mounted in the containers.
- **The key of the CA is deleted** as soon as the certificates are signed, so nobody can use it to issue others.
- **Valid certificates are kept**, so an imported CA keeps working. The whole set, CA included, is created again when a
  certificate is missing, not valid, or less than 30 days from its expiry. They last 825 days.

| Environment    | Created by                                                                                   | Kept in                                                                                              |
|----------------|----------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------|
| Docker Compose | The `tls-certs` container, which runs before the gateway and the frontend, and exits         | The `tls_certs` volume                                                                               |
| Kubernetes     | `scripts/k8s/create-tls-secrets.sh`, run by `./gradlew deploy` (or `./gradlew createTlsSecrets`) | The `munchies-k8s-tls-certs` Docker volume, copied to the `<service>-tls` Secrets and to the `munchies-ca` ConfigMap used by Prometheus |

To start over with a new CA:

```bash
./gradlew composeDown -Preset                                       # Compose: also deletes the databases
docker volume rm munchies-k8s-tls-certs && ./gradlew deploy         # Kubernetes
```

## Configuration

TLS is off unless it is configured, so that unit tests and single services can run with no certificate.

| Component                      | Setting                                   | Effect                                                                                                                       |
|--------------------------------|-------------------------------------------|------------------------------------------------------------------------------------------------------------------------------|
| `frontend-service`             | `LISTEN_SCHEME` (`http` or `https`)       | Selects the nginx configuration in `frontend-service/nginx/listen`. With `https`, nginx also verifies the gateway's certificate |
| `frontend-service`             | `GATEWAY_URL`                             | Address of the gateway, with its scheme                                                                                      |
| `gateway-service`              | `TLS_CERT_FILE`, `TLS_KEY_FILE`           | Certificate and key. With only one of them, or with a file that cannot be read, the gateway does not start                   |
| Chart `helm/munchies-service`  | `tls.enabled`                             | Mounts the certificate of the service in `/certs`, and switches its readiness probe and its metrics to HTTPS                 |

Callers verify the certificate they receive: nginx, Prometheus, the k6 load test, the end-to-end tests and the health
checks in Compose. There are two exceptions:

- the **Vite dev server** skips the check when it forwards API calls to the gateway on `localhost`;
- the **readiness probes** of Kubernetes never verify certificates, by design.

## Adding HTTPS to another service

1. Add the service to the `command` of `tls-certs` in `config/service/docker-compose.yml`, and to `SERVICES` in
   `scripts/k8s/create-tls-secrets.sh`. A new name makes the script create a new CA, to be imported again.
2. Make the service read its certificate and key. For an Express service, see `readTlsOptions` in `gateway-service`.
3. In Compose, mount the `tls_certs` volume, make the service wait for `tls-certs`, and update its health check. On
   Kubernetes, set `tls.enabled` in its values file.
4. Change the scheme in the address that its callers use, and make them trust the CA.

## Limits

- **Behind the gateway nothing is encrypted**: calls between services, Kafka, MongoDB and the export of traces. They stay
  inside the Compose network or the cluster. Encrypting them all would need certificates for every service, or a service
  mesh, which is out of proportion for this project.
- **Services do not authenticate their callers.** On Kubernetes only the gateway is published outside the cluster, but no
  rule limits the traffic between namespaces.
- **Compose still publishes the other services**, over HTTP, on the ports of the host. They are meant for development.
- **The certificates are for local use.** They do not cover the IP address of Minikube, so use `port-forward` instead of
  the `NodePort` to reach the gateway. A public deployment would need a domain, and certificates from a public CA.
- **No HSTS header is sent**: browsers would apply it to everything else that runs on `localhost`.

## Troubleshooting

| Symptom                                                              | Cause and solution                                                                                                                   |
|----------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------|
| The browser warns about the certificate, after importing the CA      | The CA was created again (for instance by `composeDown -Preset`), or it is the one of the other environment: import the current one  |
| `Empty reply` or `connection reset` from port 8086                   | The request uses `http://`: the gateway only answers to `https://`                                                                   |
| Pods of the frontend or the gateway stay in `ContainerCreating`      | Their Secret is missing, usually after installing the chart by hand: run `scripts/k8s/create-tls-secrets.sh`                         |
| The frontend answers 502 to API calls, and its log says `certificate verify` | Frontend and gateway hold certificates of different CAs: restart both                                                        |
