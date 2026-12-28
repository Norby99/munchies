#!/bin/sh
#
# Creates a local certificate authority (CA) and one certificate per service given as argument:
#
#   $CERTS_DIR/ca.crt              CA certificate, what clients have to trust
#   $CERTS_DIR/<service>/tls.crt   certificate, valid for the service name (in Compose and in
#                                  Kubernetes) and for localhost
#   $CERTS_DIR/<service>/tls.key   private key
#
# Existing certificates are kept, so a CA imported in a browser stays valid across restarts. The
# whole set is created again when one is missing, invalid, or about to expire: the CA key is deleted
# after signing, so that nobody can issue other certificates with it, and it cannot sign later ones.
#
# Usage: generate-certs <service>...

set -eu

CERTS_DIR=${CERTS_DIR:-/certs}
VALIDITY_DAYS=825 # the longest validity Apple clients accept
RENEW_BEFORE_SECONDS=$((30 * 24 * 3600))

if [ "$#" -eq 0 ]; then
  echo "Usage: generate-certs <service>..." >&2
  exit 1
fi

is_valid() {
  dir="$CERTS_DIR/$1"
  [ -s "$dir/tls.key" ] &&
    openssl verify -CAfile "$CERTS_DIR/ca.crt" -verify_hostname "$1" "$dir/tls.crt" >/dev/null 2>&1 &&
    openssl x509 -in "$dir/tls.crt" -noout -checkend "$RENEW_BEFORE_SECONDS" >/dev/null
}

all_valid() {
  for service in "$@"; do
    is_valid "$service" || return 1
  done
}

if all_valid "$@"; then
  echo "Certificates are still valid, keeping them: $*"
  exit 0
fi

umask 077
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

openssl req -x509 -newkey rsa:2048 -nodes -days "$VALIDITY_DAYS" -subj "/CN=Munchies local CA" \
  -addext "basicConstraints=critical,CA:TRUE,pathlen:0" -addext "keyUsage=critical,keyCertSign" \
  -keyout "$work/ca.key" -out "$work/ca.crt" 2>/dev/null

for service in "$@"; do
  dir="$CERTS_DIR/$service"
  mkdir -p "$dir"
  cat >"$work/extensions" <<EOF
basicConstraints=critical,CA:FALSE
keyUsage=critical,digitalSignature,keyEncipherment
extendedKeyUsage=serverAuth
subjectAltName=DNS:$service,DNS:$service.$service.svc.cluster.local,DNS:localhost,IP:127.0.0.1,IP:::1
EOF
  openssl req -newkey rsa:2048 -nodes -subj "/CN=$service" \
    -keyout "$dir/tls.key" -out "$work/service.csr" 2>/dev/null
  openssl x509 -req -in "$work/service.csr" -days "$VALIDITY_DAYS" -extfile "$work/extensions" \
    -CA "$work/ca.crt" -CAkey "$work/ca.key" -CAcreateserial -out "$dir/tls.crt" 2>/dev/null
  chmod 755 "$dir"
  chmod 644 "$dir/tls.crt" # the key stays readable by root only
done

# Last on purpose: an interrupted run leaves no matching CA, so the next one starts over.
cp "$work/ca.crt" "$CERTS_DIR/ca.crt"
chmod 644 "$CERTS_DIR/ca.crt"
echo "Created a new local CA and the certificates of: $*"
