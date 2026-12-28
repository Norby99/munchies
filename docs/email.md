# Email

`notification-service` sends the emails of the system. Today there is one: the key that verifies the address of a user,
sent on registration and whenever the pending key can no longer be used.

```text
user-service -> Kafka -> notification-service -> Mailpit -> inbox at http://localhost:8025
                                                        \-> real provider (optional)
```

[Mailpit](https://mailpit.axllent.org) is not a mail server: it hosts no mailbox and receives nothing from the internet.
It accepts the emails of `notification-service`, shows them in a web page and, if told so, forwards them to a provider
that delivers them.

## Reading the emails

After `./gradlew composeUp`, open `http://localhost:8025`. Nothing leaves your machine, so any address works, even one
that does not exist. The emails are lost when the container is recreated.

On Kubernetes, forward the port first:

```bash
kubectl port-forward -n notification-service service/mailpit 8025
```

The inbox has no login and shows the verification keys. For this reason it is only published on your machine, and never
outside the cluster.

## Sending real emails

You need an account at a provider that accepts SMTP. With Gmail, create an
[app password](https://support.google.com/accounts/answer/185833): the one of the account does not work.

Write its settings in a `.env` file in the root of the repository, which Git ignores, then run `./gradlew composeUp`:

```bash
MAIL_RELAY_HOST=smtp.gmail.com
MAIL_RELAY_USERNAME=someone@example.com
MAIL_RELAY_PASSWORD=the-app-password
MAIL_FROM=Munchies <someone@example.com>
```

| Variable              | Default                             | Meaning                                                          |
|-----------------------|-------------------------------------|------------------------------------------------------------------|
| `MAIL_RELAY_HOST`     | none                                | Provider to forward to. Without it, emails stay in the inbox     |
| `MAIL_RELAY_PORT`     | `587`                               |                                                                  |
| `MAIL_RELAY_STARTTLS` | `true`                              | Encrypts the connection to the provider                          |
| `MAIL_RELAY_AUTH`     | `plain`                             | `plain`, `login`, `cram-md5` or `none`                           |
| `MAIL_FROM`           | `Munchies <no-reply@munchies.local>` | The sender. Usually it must be the address of the account        |

From then on **every** email is really sent, also to the made-up addresses of the end-to-end tests: remove the settings
before running them.

On Kubernetes, the same settings go in an optional Secret, with the names Mailpit gives them. Also set `MAIL_FROM` in
`k8s/notification-service/deployment.yml`:

```bash
kubectl create secret generic mailpit-relay -n notification-service \
  --from-literal=MP_SMTP_RELAY_HOST=smtp.gmail.com --from-literal=MP_SMTP_RELAY_PORT=587 \
  --from-literal=MP_SMTP_RELAY_STARTTLS=true --from-literal=MP_SMTP_RELAY_AUTH=plain \
  --from-literal=MP_SMTP_RELAY_USERNAME="$MAIL_USERNAME" --from-literal=MP_SMTP_RELAY_PASSWORD="$MAIL_PASSWORD" \
  --from-literal=MP_SMTP_RELAY_ALL=true
```

## When something is down

- **Mailpit**: `notification-service` fails to process the event, so Kafka delivers it again until the email is sent.
- **Kafka**: registration still works, and `user-service` keeps trying to publish the key for two minutes. After that the
  key is lost, and a new one is only sent once the first has expired, after 24 hours.
- **The provider**: Mailpit has already accepted the email, so nobody tries again. It is still in the inbox.
