FROM mcr.microsoft.com/devcontainers/java:1-21-bookworm

# Remove the stale Yarn APT repo shipped in the base image so devcontainer
# features can run `apt-get update` without failing on NO_PUBKEY 62D54FD4003F6525.
RUN rm -f /etc/apt/sources.list.d/yarn.list
