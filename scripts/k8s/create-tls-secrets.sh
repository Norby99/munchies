#!/usr/bin/env bash
# Creates the local CA and the certificates of the services that serve HTTPS (see config/tls), and
# stores them in the cluster:
#   Secret <service>-tls      in the namespace of each service: tls.crt, tls.key and ca.crt
#   ConfigMap munchies-ca     in the observability namespace: ca.crt, for the scrapes of Prometheus
#
# Run by `./gradlew deploy` before anything else is installed; safe to repeat. The certificates are
# kept in a Docker volume, so the CA stays the same across deployments, and even across clusters,
# until they are about to expire. To start over with a new CA: docker volume rm munchies-k8s-tls-certs
#
# Environment overrides:
#   KUBECTL - kubectl command (default: "minikube kubectl --")
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
KUBECTL=${KUBECTL:-"minikube kubectl --"}
IMAGE=munchies-tls-certs:latest
VOLUME=munchies-k8s-tls-certs
SERVICES=(frontend-service gateway-service)

apply() { $KUBECTL "$@" --dry-run=client -o yaml | $KUBECTL apply -f -; }

docker build --quiet --tag "$IMAGE" "$ROOT/config/tls" >/dev/null
docker run --rm --network none --volume "$VOLUME:/certs" "$IMAGE" "${SERVICES[@]}"

# Holds the private keys for as long as the script runs: mktemp makes it readable by its owner only.
CERTS="$(mktemp -d)"
trap 'rm -rf "$CERTS"' EXIT
docker run --rm --network none --volume "$VOLUME:/certs:ro" --entrypoint tar "$IMAGE" -C /certs -c . |
  tar -x --no-same-owner -C "$CERTS"

for service in "${SERVICES[@]}"; do
  apply create namespace "$service"
  apply create secret generic "$service-tls" -n "$service" --type kubernetes.io/tls \
    --from-file="$CERTS/$service/tls.crt" --from-file="$CERTS/$service/tls.key" --from-file="$CERTS/ca.crt"
done

apply create namespace observability
apply create configmap munchies-ca -n observability --from-file="$CERTS/ca.crt"
