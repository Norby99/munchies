# One-shot generator of the local TLS certificates, see generate-certs.sh. The script is copied into the
# image, not mounted: from the dev container the Docker daemon cannot see the repository's paths.
FROM alpine:3.22
RUN apk add --no-cache openssl
COPY generate-certs.sh /usr/local/bin/generate-certs
RUN chmod 755 /usr/local/bin/generate-certs
ENTRYPOINT ["generate-certs"]
