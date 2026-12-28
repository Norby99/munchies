# Security

## Trust boundaries

The gateway is the boundary of the system: it treats whatever arrives from a client as untrusted, while services trust
what they receive from the gateway, and handle no tokens. This centralizes the security logic in one place, and it
relies on internal services being unreachable from outside (`NFR12`).

## Authentication

| Who                | Where             | How                                                                                           | Why                                                                                        |
|--------------------|-------------------|-----------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------|
| Users, on login    | `user-service`    | Email or username, and password, checked against the stored hash                              | Credentials stay inside the context that owns them                                         |
| Users, on requests | `gateway-service` | A signed token in a cookie, verified on each protected request with no call to `user-service` | Sessions keep working if `user-service` is down, and replicas need no shared session store |
| Email ownership    | `user-service`    | A key sent to the email address                                                               | Proving that the address belongs to the user (`FR-A3`)                                     |
| Service to service | None              | Calls inside the cluster are not authenticated                                                | The network is assumed to be trusted; see the limits below                                 |

Tokens make sessions stateless, which matters for scaling (`NFR1`), but it makes revocation harder: a token stays valid
until it expires unless a shared revocation list is checked. Their lifetime is limited to 7 days (`NFR14`). Each token
has an id. Logging out adds it to a list that the gateway keeps in memory and checks on each protected request, until
the token expires.

Brute-force attacks on a single account are limited by locking it after 3 consecutive failures (`FR-A4`).

## Authorization

Access control is **role-based** at the gateway, and **ownership-based** inside services.

### Roles

Each route of the API contract declares the minimum role it requires, and the gateway enforces it before forwarding.
Roles are ordered, so a manager can do everything a customer can.

| Role       | Access rights                                                                                                |
|------------|--------------------------------------------------------------------------------------------------------------|
| Anonymous  | Register, log in                                                                                             |
| `CUSTOMER` | Own account, including email verification; read restaurants and menus; place, change, cancel and read orders |
| `MANAGER`  | All of the above; create and manage restaurants, menus, categories and items                                 |

| Status             | Meaning                                            |
|--------------------|----------------------------------------------------|
| `401 Unauthorized` | The token is missing or invalid                    |
| `403 Forbidden`    | The token is valid, but the role is not sufficient |

Since the contract is shared with the service, the required role is declared in a single place, next to the path.

### Ownership

A role alone cannot express "only the manager of this restaurant". The gateway therefore passes the caller's id, taken
from the verified token and never from the request body, and `restaurant-service` compares it with the owner of the
restaurant.

## Cryptographic schemas

| Use            | Schema                                      | Purpose                                                           |
|----------------|---------------------------------------------|-------------------------------------------------------------------|
| Session tokens | JWT signed with HMAC                        | Integrity: a client cannot change its id or role without the key  |
| Passwords      | Salted hash, with a random salt per user    | No clear password is stored, and equal passwords hash differently |
| Email keys     | Random, single use, valid for 24 hours      | Only who reads the mailbox can verify the address                 |
| Transport      | HTTPS from the client to the gateway        | Confidentiality of credentials and tokens in transit              |

The cookie holding the token has these attributes:

| Attribute       | Effect                                                   |
|-----------------|----------------------------------------------------------|
| `httpOnly`      | Scripts cannot read it, which limits the impact of XSS   |
| `secure`        | It is only sent over HTTPS                               |
| `sameSite: lax` | It is not sent on cross-site requests, which limits CSRF |

Tokens are not encrypted, since they only hold the user id and role, and no sensitive data. Logs never contain the
payloads of requests, which may hold credentials or personal data (`NFR13`).

### Transport

The gateway and the web server have a certificate each, and the web server verifies the one of the gateway before
forwarding a request, so credentials and tokens never travel in clear between the client and the gateway. Private keys
are created on the machine that runs the system, and are never part of the repository or of an image. The
[HTTPS guide](https://github.com/Norby99/munchies/blob/master/docs/https.md) describes how certificates are created and
configured.

## Limits of the current design

- Services trust the caller's id they receive. They cannot be reached from outside the cluster (`NFR12`), but whoever
  gets inside it can call them directly and act as any user (see [Infrastructure](infrastructure.md)). With Docker
  Compose, meant for development, services are also published on the ports of the host.
- The list of closed sessions is not shared between the replicas of the gateway and is lost on restart: after a logout, a
  copy of the token is refused only by the replica that handled it (`NFR14`).
- Logging out closes one session: the other sessions of the user, and a WebSocket already open with the same token, are
  not closed.
- The signing key is fixed in the configuration, so whoever reads it can forge a token (`NFR14`).
- A route of the gateway returns a valid token to anyone. It only exists while the load test runs, which turns it on and
  off.
- Ownership is only checked by `restaurant-service`. Orders can be read by any logged user, and advancing an order only
  requires the customer role (`FR-A8`, `FR-O5`).
- Traffic is encrypted up to the gateway. Behind it, calls between services, and those to databases and broker, travel in
  clear on a network that is assumed to be trusted.
- Certificates are signed by a CA created on the machine that runs the system, so each client has to be told to trust it.
  A public deployment would use a public CA.
