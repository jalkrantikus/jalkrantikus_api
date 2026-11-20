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

## Persistence and security decisions

Flyway creates the schema from `src/main/resources/db/migration` on startup, and Hibernate only validates it (`ddl-auto=validate`); add a new `V<n>__*.sql` migration for every schema change. The schema has a unique constraint on `users.mobile_number`, a partial index for looking up the latest active OTP per number, and an index on `otp_verifications.expires_at`. OTP data is separate from users. New issuance invalidates the prior active OTP; BCrypt stores only salted hashes; successful/expired/exhausted codes are invalidated. Generation uses `SecureRandom`, resend and verification attempts are limited, timestamps are stored as UTC `timestamptz`, and JWT subject is the user ID (a UUID). The profile request has no user-ID or mobile-number field, so ownership comes exclusively from the verified JWT.

`ExpiredOtpCleanupJob` deletes expired OTP rows every 15 minutes (`otp.cleanup-interval`); application code independently enforces expiry, so an expired OTP can never be used while waiting for deletion. The service serializes OTP operations within one application instance. For horizontally scaled deployment, add row locking (`SELECT ... FOR UPDATE`) or an atomic conditional update as part of the deployment design.

## Tests

```bash
JWT_SECRET='a-test-secret-that-is-at-least-thirty-two-bytes' mvn test
```

Unit tests cover secure generation/hashing, success/reuse, expiry, attempt and resend limits, JWT validity/expiry, and authenticated profile ownership. Run the application against a disposable PostgreSQL database in CI to validate the Flyway migrations and Hibernate mapping.
