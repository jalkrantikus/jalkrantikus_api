# Jalkrantikus API

Spring Boot/PostgreSQL API providing passwordless Indian mobile-number authentication and authenticated profile management.

## Requirements and configuration

* Java 17, Maven 3.9+, and PostgreSQL 14+ with an empty `jalkranti` database (`createdb -U postgres jalkranti`).

### Environments

Every run needs exactly one environment profile, set with `spring.profiles.active` or `SPRING_PROFILES_ACTIVE`. The app refuses to start with none, more than one, or an unknown one.

| | `local` | `dev` | `prod` |
|---|---|---|---|
| Where | A developer's machine | Shared dev/test server | Live server |
| Config file | `application-local.properties` | `application-dev.properties` | `application-prod.properties` |
| OTP | Logged and returned as `devOtp` (no SMS) | SMS via 2Factor (`OTP_DELIVERY=log` possible) | SMS only; `log` is refused at startup |
| Database | Defaults to `localhost:5432/jalkranti`, user `postgres` | Defaults to `localhost:5432/jalkranti`, user `jalkranti` | `DB_URL` and `DB_USERNAME` required |
| MQTT | On, `tcp://localhost:1883` | On, `tcp://127.0.0.1:1883` | On, `tcp://127.0.0.1:1883`; `MQTT_PASSWORD` required |
| Swagger | On | On | Off unless `SWAGGER_ENABLED=true` |
| Logging | `com.jalkrantikus` at DEBUG | INFO | INFO |

`application.properties` holds settings shared by all three. Secrets never go in these files.

### Secrets and variables

* `DB_PASSWORD` and `JWT_SECRET` (random, at least 32 bytes): **required** everywhere.
* `TWO_FACTOR_API_KEY`: required wherever OTPs go by SMS (always in `prod`). Optional: `TWO_FACTOR_TEMPLATE_NAME` (default `JKUSOTPVERIFICATION`), `TWO_FACTOR_BASE_URL` (default `https://2factor.in`).
* `MQTT_PASSWORD`: the API's broker login (see "Pump telemetry over MQTT").
* On a developer machine, copy `secrets.properties.example` to `secrets.properties` in the project root (git-ignored) and fill it in; it already selects the `local` profile. On servers, set `SPRING_PROFILES_ACTIVE` and the variables in the service's environment instead. Real environment variables always win over the file.
* Optional everywhere: `SERVER_PORT` (default `8081`), `OTP_DELIVERY` (`sms` or `log`), `JWT_EXPIRATION` (ms, default `86400000`), `OTP_LENGTH` (`6`), `OTP_EXPIRY_MINUTES` (`5`), `OTP_MAX_ATTEMPTS` (`5`), `OTP_RESEND_INTERVAL_SECONDS` (`30`).

With `OTP_DELIVERY=log` (the `local` default) no SMS is sent: the OTP is written to the log and `POST /api/auth/send-otp` returns it as `devOtp`, so you can copy it straight from Swagger. Anyone who can reach such a server can log in as any number, which is why `prod` refuses it. With `sms`, OTPs go through 2Factor.in using the configured template; if the API key or template is missing, or the gateway fails, delivery is rejected with 503 (fail closed).

In IntelliJ, either rely on `secrets.properties` or set **Active profiles: `local`** (or VM option `-Dspring.profiles.active=local`) in the run configuration. From a terminal:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

## API documentation

With the application running, open Swagger UI at
`http://localhost:8081/swagger-ui.html`. The UI documents the `/api/**`
endpoints and includes an **Authorize** button for calling protected endpoints
with the JWT returned by `/api/auth/verify-otp`. Paste the token into the bearer
authorization dialog; the UI retains it while the page is open.

The generated OpenAPI documents are also available directly:

* JSON: `http://localhost:8081/v3/api-docs/jalkrantikus-api`
* YAML: `http://localhost:8081/v3/api-docs/jalkrantikus-api.yaml`

## API and login flow

| Method | Path | Authentication | Purpose |
|---|---|---|---|
| POST | `/api/auth/send-otp` | Public | Generate and deliver an OTP |
| POST | `/api/auth/verify-otp` | Public | Verify OTP, create/find user, return JWT |
| POST | `/api/auth/logout` | Bearer | No-op stateless logout |
| GET | `/api/users/me` | Bearer | Current profile |
| PUT | `/api/users/me/profile` | Bearer | Complete/update current profile |

```bash
# 1. In the local profile, the response contains the code as devOtp (it is also logged).
curl -X POST http://localhost:8081/api/auth/send-otp \
  -H 'Content-Type: application/json' -d '{"mobileNumber":"9876543210"}'

# 2. Exchange the one-time code for a JWT.
curl -X POST http://localhost:8081/api/auth/verify-otp \
  -H 'Content-Type: application/json' -d '{"mobileNumber":"9876543210","otp":"123456"}'

# 3. Complete the profile using accessToken from step 2.
curl -X PUT http://localhost:8081/api/users/me/profile \
  -H 'Content-Type: application/json' -H "Authorization: Bearer $TOKEN" \
  -d '{"firstName":"Dnyan","lastName":"Patil","village":"Diksal","taluka":"Kalamb","district":"Dharashiv","state":"Maharashtra","pincode":"413507"}'

curl http://localhost:8081/api/users/me -H "Authorization: Bearer $TOKEN"
```

The Android client sends a mobile number, displays the OTP entry screen, then securely stores the returned JWT. It routes to mandatory profile completion when `user.profileCompleted` is `false`, otherwise to home. Every protected call sends `Authorization: Bearer <token>`. Logout consists of deleting the token on the device; the endpoint does not create server sessions.

## Pump telemetry over MQTT

A gateway at each pump (e.g. ESP32 + 4G modem reading the starter/meter over Modbus RS-485) publishes readings to an MQTT broker; the API subscribes and stores them.

```
pump controller --Modbus RS-485--> gateway --MQTT (4G)--> broker (Mosquitto) --> API --> PostgreSQL
```

| Method | Path | Authentication | Purpose |
|---|---|---|---|
| POST | `/api/pumps` | Bearer | Register a pump `{"deviceId":"PUMP-001","name":"Well pump"}` to the current user |
| GET | `/api/pumps` | Bearer | Current user's pumps with `lastSeenAt` |
| GET | `/api/pumps/{deviceId}/telemetry/latest` | Bearer | Latest reading |
| GET | `/api/pumps/{deviceId}/telemetry?from=&to=` | Bearer | Readings, oldest first (ISO-8601; default last 24 h, max 7 days) |

**Message format.** Topic `pumps/{deviceId}/telemetry`, QoS 1, JSON body:

```json
{"ts":"2026-11-20T10:15:00Z","voltageR":231.4,"voltageY":229.8,"voltageB":232.1,
 "currentR":12.3,"currentY":12.1,"currentB":12.6,"frequency":50.0,"fault":0,
 "powerR":2.6,"powerY":2.5,"powerB":2.7,"powerTotal":7.8}
```

Voltages must be 0–500, currents 0–50, frequency 0–60 and `fault` (the raw 16-bit fault register) 0–65535; these are required. Power values are optional, must be ≥ 0, and are stored as sent. `ts` is optional; when missing or more than 5 minutes ahead of the server clock, the receive time is used. Messages from unregistered devices, malformed JSON and out-of-range values are dropped with a warning in the log. A redelivered message with the same `ts` is stored once.

**Trust model.** The device id comes from the topic, never the body. The broker must authenticate every gateway (username = deviceId) and its ACL must allow each one to publish only to its own topic (`mqtt/mosquitto/acl`). Registering a pump through the API does not create its broker login; that is done on the broker.

**Running a local broker** (Docker):

```bash
cd mqtt
# Create the API's login, then one login per pump (username = deviceId).
docker run --rm -v "$PWD/mosquitto:/mosquitto/config" eclipse-mosquitto:2.0.18 mosquitto_passwd -c -b /mosquitto/config/passwd jalkrantikus-api '<api password>'
docker run --rm -v "$PWD/mosquitto:/mosquitto/config" eclipse-mosquitto:2.0.18 mosquitto_passwd -b /mosquitto/config/passwd PUMP-001 '<pump password>'
docker compose up -d
```

**Without Docker (Windows):** install Mosquitto from mosquitto.org (or `winget install EclipseFoundation.Mosquitto`), then from `mqtt\mosquitto`:

```powershell
& "C:\Program Files\mosquitto\mosquitto_passwd.exe" -c -b passwd jalkrantikus-api '<api password>'
& "C:\Program Files\mosquitto\mosquitto_passwd.exe" -b passwd PUMP-001 '<pump password>'
& "C:\Program Files\mosquitto\mosquitto.exe" -c mosquitto-windows.conf -v
```

If port 1883 is busy, the installer's Windows service is running; stop it with `Stop-Service mosquitto`. Use `mosquitto_pub.exe` from the same folder to simulate a pump. Windows PowerShell 5.1 strips unescaped double quotes from arguments to programs, so escape them as `\"`:

```powershell
& "C:\Program Files\mosquitto\mosquitto_pub.exe" -u PUMP-001 -P '<pump password>' -q 1 -t pumps/PUMP-001/telemetry -m '{\"voltageR\":231,\"voltageY\":230,\"voltageB\":232,\"currentR\":12,\"currentY\":12,\"currentB\":12.5,\"frequency\":50,\"fault\":0}'
```

Then set `MQTT_PASSWORD` (environment or `secrets.properties`) and start the API. MQTT is on by default in the `local`, `dev` and `prod` profiles; set `MQTT_ENABLED=false` to run without a broker. Optional: `MQTT_USERNAME` (default `jalkrantikus-api`), `MQTT_BROKER_URL` (default `tcp://localhost:1883` locally, `tcp://127.0.0.1:1883` on servers, where the broker runs on the same machine), `MQTT_CLIENT_ID` (default `jalkrantikus-api`, must be unique per running instance), `MQTT_TOPIC` (default `pumps/+/telemetry`; with several API instances use a shared subscription such as `$share/api/pumps/+/telemetry`) and `MQTT_QOS` (default `1`).

The API never waits for the broker at startup: it retries every 10 s and reconnects automatically after drops. It uses a persistent session, so the broker queues QoS 1 readings while the API is down. Simulate a pump after registering `PUMP-001`:

```bash
docker compose exec mosquitto mosquitto_pub -u PUMP-001 -P '<pump password>' -q 1 -t pumps/PUMP-001/telemetry \
  -m '{"voltageR":231,"voltageY":230,"voltageB":232,"currentR":12,"currentY":12,"currentB":12.5,"frequency":50,"fault":0}'
```

## Pump commands (API → pump)

The owner of a pump can send it one of a fixed set of commands. The API publishes it to the pump's own topic, and the gateway reports back what happened.

```
app --POST /api/pumps/{id}/commands--> API --pumps/{id}/commands (QoS 1)--> broker --> gateway
app <--GET .../commands/{commandId}--- API <--pumps/{id}/acks (QoS 1)------ broker <-- gateway
```

| Method | Path | Authentication | Purpose |
|---|---|---|---|
| POST | `/api/pumps/{deviceId}/commands` | Bearer | Send `{"type":"START"}` or `{"type":"SET_INTERVAL","params":{"seconds":60}}`; 202 with the command |
| GET | `/api/pumps/{deviceId}/commands/{commandId}` | Bearer | Status of one command |
| GET | `/api/pumps/{deviceId}/commands` | Bearer | 50 most recent commands, newest first |

| Type | Params | Valid for |
|---|---|---|
| `START`, `STOP`, `RESET_FAULT`, `REQUEST_READING` | none | 2 minutes |
| `SET_INTERVAL` | `{"seconds": 10–3600}` | 24 hours |

The list lives in `CommandType`; change it there when the gateway firmware supports different commands.

**Message to the gateway** (topic `pumps/{deviceId}/commands`, QoS 1, not retained):

```json
{"commandId":"6b09d4b5-...","type":"SET_INTERVAL","params":{"seconds":60},"issuedAt":"2026-12-21T17:11:29Z","expiresAt":"2026-12-22T17:11:29Z"}
```

**Gateway's reply** (topic `pumps/{deviceId}/acks`, QoS 1): `{"commandId":"...","status":"received"}` as soon as it has the command, then `{"commandId":"...","status":"done"}` or `{"commandId":"...","status":"failed","message":"Dry run protection active"}`.

**Status:** `PENDING` (saved) → `SENT` (the broker has it) → `ACKNOWLEDGED` (`received`) → `DONE` / `FAILED`. A command with no outcome by `expiresAt` becomes `EXPIRED` (checked every 30 s, `PUMP_COMMAND_EXPIRY_CHECK_INTERVAL` / `pump.command-expiry-check-interval`). A `done`/`failed` that arrives after expiry is still recorded, because the pump reports what it actually did. If the broker can't be reached, the request fails with 503 and the command is `FAILED`.

**Rules:**

* Only the pump's owner can send, at most 5 commands per pump per minute (429 beyond).
* The broker queues a command while the gateway is offline, as long as the gateway uses a persistent session (clean session off, fixed client id) and subscribes at QoS 1. **The gateway must ignore a command whose `expiresAt` has passed.** This is what stops a START sent hours ago from switching a motor on when the gateway reconnects.
* An ack only counts for a command that was sent to the same device, and the broker ACL lets each gateway read only its own commands and write only its own acks (`mqtt/mosquitto/acl`). After changing the ACL, restart Mosquitto.
* `MQTT_ACK_TOPIC` (default `pumps/+/acks`) sets the API's ack subscription.

## Persistence and security decisions

Flyway creates the schema from `src/main/resources/db/migration` on startup, and Hibernate only validates it (`ddl-auto=validate`); add a new `V<n>__*.sql` migration for every schema change. The schema has a unique constraint on `users.mobile_number`, a partial index for looking up the latest active OTP per number, and an index on `otp_verifications.expires_at`. OTP data is separate from users. New issuance invalidates the prior active OTP; BCrypt stores only salted hashes; successful/expired/exhausted codes are invalidated. Generation uses `SecureRandom`, resend and verification attempts are limited, timestamps are stored as UTC `timestamptz`, and JWT subject is the user ID (a UUID). The profile request has no user-ID or mobile-number field, so ownership comes exclusively from the verified JWT.

`ExpiredOtpCleanupJob` deletes expired OTP rows every 15 minutes (`otp.cleanup-interval`); application code independently enforces expiry, so an expired OTP can never be used while waiting for deletion. The service serializes OTP operations within one application instance. For horizontally scaled deployment, add row locking (`SELECT ... FOR UPDATE`) or an atomic conditional update as part of the deployment design.

## Tests

```bash
JWT_SECRET='a-test-secret-that-is-at-least-thirty-two-bytes' mvn test
```

Unit tests cover secure generation/hashing, success/reuse, expiry, attempt and resend limits, JWT validity/expiry, and authenticated profile ownership. Run the application against a disposable PostgreSQL database in CI to validate the Flyway migrations and Hibernate mapping.
