# Jalkrantikus API

Spring Boot/PostgreSQL API providing passwordless Indian mobile-number authentication and authenticated profile management.

## Requirements and configuration

* Java 17, Maven 3.9+, and PostgreSQL 14+ with an empty `jalkrantikus` database (`createdb -U postgres jalkrantikus`).
* `DB_PASSWORD`: **required**, password for the database user. Optional: `DB_URL` (default `jdbc:postgresql://localhost:5432/jalkrantikus`) and `DB_USERNAME` (default `postgres`).
* `JWT_SECRET`: **required**, random, and at least 32 bytes. Never commit it.
* `TWO_FACTOR_API_KEY`: 2Factor.in API key, required outside the `dev` profile to deliver OTPs by SMS. Optional: `TWO_FACTOR_TEMPLATE_NAME` (default `JKUSOTPVERIFICATION`) and `TWO_FACTOR_BASE_URL` (default `https://2factor.in`).
* Instead of exporting these, you can copy `secrets.properties.example` to `secrets.properties` in the project root (git-ignored) and fill it in. Real environment variables take precedence.
* Optional: `JWT_EXPIRATION` (milliseconds; default `86400000`), `OTP_LENGTH` (default `6`), `OTP_EXPIRY_MINUTES` (default `5`), `OTP_MAX_ATTEMPTS` (default `5`), and `OTP_RESEND_INTERVAL_SECONDS` (default `30`).

The `dev` Spring profile enables the development OTP sender, which logs the OTP and a masked mobile suffix. Do not enable this profile in production. Outside `dev`, OTPs are sent by SMS through 2Factor.in using the configured template; if the API key or template is missing, or the gateway fails, delivery is rejected with 503 (fail closed).

```bash
export DB_PASSWORD='<postgres password>'
export JWT_SECRET="$(openssl rand -base64 48)"
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

## API documentation

With the application running, open Swagger UI at
`http://localhost:8080/swagger-ui.html`. The UI documents the `/api/**`
endpoints and includes an **Authorize** button for calling protected endpoints
with the JWT returned by `/api/auth/verify-otp`. Paste the token into the bearer
authorization dialog; the UI retains it while the page is open.

The generated OpenAPI documents are also available directly:

* JSON: `http://localhost:8080/v3/api-docs/jalkrantikus-api`
* YAML: `http://localhost:8080/v3/api-docs/jalkrantikus-api.yaml`

## API and login flow

| Method | Path | Authentication | Purpose |
|---|---|---|---|
| POST | `/api/auth/send-otp` | Public | Generate and deliver an OTP |
| POST | `/api/auth/verify-otp` | Public | Verify OTP, create/find user, return JWT |
| POST | `/api/auth/logout` | Bearer | No-op stateless logout |
| GET | `/api/users/me` | Bearer | Current profile |
| PUT | `/api/users/me/profile` | Bearer | Complete/update current profile |

```bash
# 1. In dev, read the generated code from the application log.
curl -X POST http://localhost:8080/api/auth/send-otp \
  -H 'Content-Type: application/json' -d '{"mobileNumber":"9876543210"}'

# 2. Exchange the one-time code for a JWT.
curl -X POST http://localhost:8080/api/auth/verify-otp \
  -H 'Content-Type: application/json' -d '{"mobileNumber":"9876543210","otp":"123456"}'

# 3. Complete the profile using accessToken from step 2.
curl -X PUT http://localhost:8080/api/users/me/profile \
  -H 'Content-Type: application/json' -H "Authorization: Bearer $TOKEN" \
  -d '{"firstName":"Dnyan","lastName":"Patil","village":"Diksal","taluka":"Kalamb","district":"Dharashiv","state":"Maharashtra","pincode":"413507"}'

curl http://localhost:8080/api/users/me -H "Authorization: Bearer $TOKEN"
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

Then set `MQTT_ENABLED=true`, `MQTT_USERNAME=jalkrantikus-api` and `MQTT_PASSWORD` (environment or `secrets.properties`) and start the API. Optional: `MQTT_BROKER_URL` (default `tcp://localhost:1883`; use `ssl://host:8883` in production), `MQTT_CLIENT_ID` (default `jalkrantikus-api`, must be unique per running instance), `MQTT_TOPIC` (default `pumps/+/telemetry`; with several API instances use a shared subscription such as `$share/api/pumps/+/telemetry`) and `MQTT_QOS` (default `1`). With `MQTT_ENABLED=false` (the default) the API runs without a broker.

The API never waits for the broker at startup: it retries every 10 s and reconnects automatically after drops. It uses a persistent session, so the broker queues QoS 1 readings while the API is down. Simulate a pump after registering `PUMP-001`:

```bash
docker compose exec mosquitto mosquitto_pub -u PUMP-001 -P '<pump password>' -q 1 -t pumps/PUMP-001/telemetry \
  -m '{"voltageR":231,"voltageY":230,"voltageB":232,"currentR":12,"currentY":12,"currentB":12.5,"frequency":50,"fault":0}'
```

## Persistence and security decisions

Flyway creates the schema from `src/main/resources/db/migration` on startup, and Hibernate only validates it (`ddl-auto=validate`); add a new `V<n>__*.sql` migration for every schema change. The schema has a unique constraint on `users.mobile_number`, a partial index for looking up the latest active OTP per number, and an index on `otp_verifications.expires_at`. OTP data is separate from users. New issuance invalidates the prior active OTP; BCrypt stores only salted hashes; successful/expired/exhausted codes are invalidated. Generation uses `SecureRandom`, resend and verification attempts are limited, timestamps are stored as UTC `timestamptz`, and JWT subject is the user ID (a UUID). The profile request has no user-ID or mobile-number field, so ownership comes exclusively from the verified JWT.

`ExpiredOtpCleanupJob` deletes expired OTP rows every 15 minutes (`otp.cleanup-interval`); application code independently enforces expiry, so an expired OTP can never be used while waiting for deletion. The service serializes OTP operations within one application instance. For horizontally scaled deployment, add row locking (`SELECT ... FOR UPDATE`) or an atomic conditional update as part of the deployment design.

## Tests

```bash
JWT_SECRET='a-test-secret-that-is-at-least-thirty-two-bytes' mvn test
```

Unit tests cover secure generation/hashing, success/reuse, expiry, attempt and resend limits, JWT validity/expiry, and authenticated profile ownership. Run the application against a disposable PostgreSQL database in CI to validate the Flyway migrations and Hibernate mapping.
