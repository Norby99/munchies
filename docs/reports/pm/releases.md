# Release History

This page lists every semantic-version release of _Munchies_. Non-semantic tags, such as `devcontainer`,
are left out. Releases are produced by `semantic-release` from the Conventional Commits merged into
`master`, and all modules share one version (see [release](../ds/06-release/release.md)).

In total there are 56 releases: the initial one, 3 major, 31 minor and 21 patch.

Dates are tag dates. `v0.1.0` was tagged on 2026-04-04 on a commit of 2026-02-10. _Commits_ counts the
non-merge commits since the previous release, dependency updates included.

## Phases

| Phase | Releases | Period | Main outcome |
|---|---|---|---|
| Foundations and accounts | `v0.1.0` - `v0.9.2` | April to early May | Build, pipeline, users, service skeletons |
| Core domain and gateway | `v0.10.0` - `v0.19.1` | late May to mid July | Restaurants, authentication, gateway, orders |
| Integration and frontend | `v0.20.0` - `v0.24.0` | mid July to 1 September | Frontend, tests, publication |
| Deployment and SPE closure | `v1.0.0` - `v2.0.0` | September | Kubernetes, Helm, payments, SPE delivery |
| Observability and late scope | `v2.1.0` - `v3.2.0` | October to December | Tracing, scheduling, reservations, notifications, suggestions |

## All releases

| Version | Date | Type | Commits | Highlights |
|---|---|---|---|---|
| `v0.1.0` | 2026-04-04 | Initial | 12 | Repository, Gradle build logic, `commons` multiplatform module, Git hooks, Renovate |
| `v0.2.0` | 2026-04-06 | Minor | 94 | GitHub Actions, Spotless, `commons` DDD base, first `user-service` API (create user) |
| `v0.2.1` | 2026-04-07 | Patch | 1 | Fix to the published documentation pages |
| `v0.3.0` | 2026-04-11 | Minor | 26 | User registration with password |
| `v0.4.0` | 2026-04-12 | Minor | 6 | User login, account lock after failed attempts |
| `v0.5.0` | 2026-04-12 | Minor | 10 | Password update |
| `v0.6.0` | 2026-04-13 | Minor | 7 | User profile update |
| `v0.6.1` | 2026-04-19 | Patch | 17 | TypeDoc and OpenAPI generation for Express services, npm-based Docker images |
| `v0.6.2` | 2026-04-19 | Patch | 1 | Documentation site links |
| `v0.7.0` | 2026-04-26 | Minor | 46 | Payment domain, types and repository; first MongoDB setup through Docker Compose |
| `v0.7.1` | 2026-04-26 | Patch | 2 | Release pipeline fixes (version, npm token) |
| `v0.7.2` | 2026-04-27 | Patch | 6 | Publication of Docker images to Docker Hub, shared packages consumed from npm |
| `v0.8.0` | 2026-04-28 | Minor | 13 | Base `notification-service` |
| `v0.8.1` | 2026-04-28 | Patch | 1 | Route documentation fix |
| `v0.9.0` | 2026-04-28 | Minor | 2 | Base `table-reservation-service` |
| `v0.9.1` | 2026-04-28 | Patch | 5 | Kubernetes manifests and Compose for payment, notification and reservation services |
| `v0.9.2` | 2026-05-05 | Patch | 4 | OpenAPI site generation fix |
| `v0.10.0` | 2026-05-21 | Minor | 45 | Restaurant, menu, category, item and variation use cases |
| `v0.11.0` | 2026-05-27 | Minor | 14 | Account deletion |
| `v0.12.0` | 2026-05-28 | Minor | 3 | Email confirmation |
| `v0.13.0` | 2026-06-05 | Minor | 3 | Email verification published as a Kafka message |
| `v0.13.1` | 2026-06-08 | Patch | 13 | Kafka topic initialisation fix |
| `v0.14.0` | 2026-06-10 | Minor | 20 | JSON Web Token sessions and authentication cookies |
| `v0.15.0` | 2026-06-12 | Minor | 19 | Base `gateway-service` |
| `v0.16.0` | 2026-06-15 | Minor | 16 | Validation of user requests |
| `v0.16.1` | 2026-06-15 | Patch | 2 | Token repository fix |
| `v0.17.0` | 2026-06-26 | Minor | 102 | `order-service`: use cases, controller and MongoDB repository |
| `v0.18.0` | 2026-06-29 | Minor | 35 | User endpoints on the gateway |
| `v0.19.0` | 2026-07-07 | Minor | 52 | Manager restaurant operations, first BDD scenarios |
| `v0.19.1` | 2026-07-13 | Patch | 56 | Test suites split (unit, integration, component), build cleanup |
| `v0.20.0` | 2026-07-13 | Minor | 21 | Authenticated requests through the gateway, email verification |
| `v0.20.1` | 2026-07-17 | Patch | 61 | Component and integration tests for users, API documentation, Maven publication |
| `v0.20.2` | 2026-07-17 | Patch | 3 | Dokka checks and documentation fixes |
| `v0.20.3` | 2026-07-18 | Patch | 5 | Dokka build fixes |
| `v0.20.4` | 2026-07-20 | Patch | 1 | Dokka fix |
| `v0.20.5` | 2026-07-20 | Patch | 2 | Documentation workflow fix |
| `v0.20.6` | 2026-07-20 | Patch | 1 | Maven versioning fix |
| `v0.20.7` | 2026-07-22 | Patch | 14 | User update fixes and component tests, automated Maven publication |
| `v0.21.0` | 2026-08-05 | Minor | 54 | Restaurant API with MongoDB, order routes on the gateway |
| `v0.22.0` | 2026-08-25 | Minor | 97 | Vue.js frontend: views, router, stores and API client |
| `v0.22.1` | 2026-08-25 | Patch | 1 | Account lockout fix |
| `v0.22.2` | 2026-08-25 | Patch | 5 | Automatic Maven release disabled |
| `v0.23.0` | 2026-09-01 | Minor | 74 | Order listing API, menu ownership checks, end-to-end test setup, frontend editing flows |
| `v0.24.0` | 2026-09-01 | Minor | 10 | Liveness health checks, release script |
| `v1.0.0` | 2026-09-01 | Major | 1 | Breaking release configuration fix (`semantic-release` preset) |
| `v1.1.0` | 2026-09-03 | Minor | 3 | Updated payment contract |
| `v1.2.0` | 2026-09-04 | Minor | 6 | Kubernetes manifests and HorizontalPodAutoscalers |
| `v1.3.0` | 2026-09-08 | Minor | 11 | Order payment status and pay-order route |
| `v1.4.0` | 2026-09-14 | Minor | 37 | Payment marks the order as paid and publishes a Kafka event, consumed by `notification-service` |
| `v1.5.0` | 2026-09-18 | Minor | 25 | Helm chart, Prometheus and Grafana, MongoDB health checks |
| `v1.5.1` | 2026-09-23 | Patch | 17 | SPE report and Helm documentation |
| `v2.0.0` | 2026-09-27 | Major | 8 | Completion of the SPE project (report and deployment tooling) |
| `v2.1.0` | 2026-10-28 | Minor | 72 | Observability: structured logs, OpenTelemetry tracing, Tempo |
| `v3.0.0` | 2026-11-17 | Major | 112 | Delivery scheduling, table reservations, live notifications over WebSocket, driver tracking, capacity agent |
| `v3.1.0` | 2026-11-19 | Minor | 22 | Delivery zones, kitchen setup, scheduler deployed on Kubernetes |
| `v3.2.0` | 2026-12-26 | Minor | 120 | Menu suggestions with feedback and history, delivery range map, frontend themes, development container |

## Unreleased work

61 non-merge commits after `v3.2.0`, up to 2026-12-27, belong to no release:

- the ordering assistant: proposals, confirmation and the screens for them;
- restaurant cuisines, and search by position and cuisine;
- account security: the lockout fix and random, expiring email verification keys;
- a script that fills the local database with restaurants.

## What the other reports say

The documents were written at different times, so they disagree on what exists. The most recent one applies.

| Document | Last updated | Table reservations | Delivery scheduling |
|---|---|---|---|
| [SPE](../spe/05-conclusions.md) | 2026-10-19 | Stub, not deployed | Incomplete |
| [DS](../ds/02-requirements/requirements.md) | 2026-11-13 | _Planned_ | _Planned_ |
| [SAAP](../saap/05-conclusions.md) | 2026-11-19 | Implemented, with live notifications | Implemented, state kept in memory |
| [ASW](../asw/02-requirements.md) | 2026-12-21 | Implemented | Implemented |
