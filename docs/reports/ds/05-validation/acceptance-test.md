# Acceptance test

These checks cover what the [automatic tests](automatic-testing.md) do not. They are performed by hand on the running
system, and each one refers to the acceptance criteria in the [requirements](../02-requirements/requirements.md).

## Why they are not automated

- **User interface:** the frontend has no automated tests, and usability and layout are judged by looking at them.
- **Failures and recovery:** the end-to-end tests do not stop or restart parts of the system.
- **Load:** the load test is scripted, but too heavy for CI, and its results are read from dashboards.
- **Language model:** its answers change from run to run, so their quality cannot be asserted.

## Environment

| Item              | Value                                                             |
|-------------------|-------------------------------------------------------------------|
| Application tests | Docker Compose (`./gradlew composeUp`), frontend on port 5173     |
| Operational tests | Minikube (`./gradlew deploy`), needed for replicas and dashboards |
| Browsers, devices | Firefox, desktop, on Linux                                        |

Each result is _Pass_, _Partial_ or _Fail_, with a short note unless it passes.

## Application

| ID   | Requirements              | Steps                                                                           | Expected result                                                     | Result                                                        |
|------|---------------------------|---------------------------------------------------------------------------------|---------------------------------------------------------------------|---------------------------------------------------------------|
| `M1` | `FR-N1`                   | Register a new user, then open the Mailpit inbox                                | The verification key arrives, and verifying with it succeeds        | _Partial_: the email stays in Mailpit                         |
| `M2` | `FR-N2`, `FR-N3`          | As a customer, order and pay. As the manager, advance the order, with both open | Both see each change live, without reloading                        | _Partial_: messages lack the amount, not all changes notified |
| `M3` | `FR-O1`, `FR-O5`, `FR-O7` | Order with delivery, advance it as the manager, and follow it on the order page | The status is up to date and the driver is shown on the map         | _Pass_                                                        |
| `M4` | `FR-T1`, `FR-T2`          | Book a table, move the booking, then cancel it                                  | Each change is shown in the bookings of customer and manager        | _Pass_                                                        |
| `M5` | `FR-R1` to `FR-R4`        | As a manager, create a restaurant with its menu, and draw a delivery zone       | The data is still there after reloading, and customers see the menu | _Pass_                                                        |
| `M6` | `FR-S3`, `FR-S4`          | Ask the assistant for a proposal with the real model, then confirm it           | The dishes fit the request, and the confirmed orders are created    | _Pass_                                                        |
| `M7` | `NFR19`                   | Repeat `M2` to `M5` at phone, tablet and desktop widths                         | Every feature can be used, with nothing cut off or overlapping      | _Pass_                                                        |

For `M6`, start the system with `scripts/compose-up-gemini.sh`, which asks for a Gemini API key.

## Operation

| ID    | Requirements     | Steps                                                             | Expected result                                                             | Result                                                   |
|-------|------------------|-------------------------------------------------------------------|-----------------------------------------------------------------------------|----------------------------------------------------------|
| `M8`  | `NFR1`, `NFR2`   | Run the load test with 150 virtual users                          | Replicas grow and then shrink; p95 below 1500 ms, under 5% failures         | _Partial_: only `gateway-service` was load tested        |
| `M9`  | `NFR3`           | Delete a pod of a service                                         | A new pod becomes ready and receives traffic, with no intervention          | _Pass_                                                   |
| `M10` | `NFR4`           | Stop `restaurant-service`, then use the application               | Unrelated features work; dependent ones fail within 10 seconds              | _Pass_                                                   |
| `M11` | `NFR6`           | Stop `notification-service`, register a user, then start it again | Registration works, and the email arrives after the restart                 | _Pass_                                                   |
| `M12` | `NFR7`           | Restart all services and databases                                | Data written before is readable; scheduler bookings are expected to be lost | _Pass_                                                   |
| `M13` | `NFR15`, `NFR16` | Place an order, then look for it in Grafana                       | Metrics, logs and one trace through all the services involved               | _Partial_: requests through the scheduler are not traced |

## Expected failures

Some criteria are known not to hold yet, so these checks can only pass in part:

- `FR-N1`: the email stays in the local inbox, unless a real provider is configured.
- `FR-N2`: the message shown does not hold the amount.
- `FR-N3`: only users connected at that moment are notified, and the restaurant is not alerted of every change.
- `NFR1`, `NFR2`: loadtest was only run on gateway-service, as an upper-bound limit. 
- `NFR15`, `NFR16`: Payment gives a full trace, but requests that go through scheduler are not traced.

`NFR5` is not checked, since no circuit breaker has been implemented.
