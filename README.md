# Jalkrantikus API

Spring Boot/MongoDB API providing passwordless Indian mobile-number authentication and authenticated profile management.

## Requirements and configuration

* Java 17, Maven 3.9+, and MongoDB 6+.
* `MONGODB_URI` (for example `mongodb://localhost:27017/jalkrantikus`).
* `JWT_SECRET`: **required**, random, and at least 32 bytes. Never commit it.
* `TWO_FACTOR_API_KEY`: **required outside the `dev` profile**. Use the API key from a
  [2Factor.in](https://2factor.in/) trial account; OTP sends consume only the free credits available on that account.
* Optional: `TWO_FACTOR_TEMPLATE_NAME` for an approved 2Factor OTP template. Leave it unset to use the provider default.
* Optional: `JWT_EXPIRATION` (milliseconds; default `86400000`), `OTP_LENGTH` (default `6`), `OTP_EXPIRY_MINUTES` (default `5`), `OTP_MAX_ATTEMPTS` (default `5`), and `OTP_RESEND_INTERVAL_SECONDS` (default `30`).

The `dev` Spring profile enables the development OTP sender, which logs the OTP and a masked mobile suffix. Do not enable this profile in production. Every other profile sends the application-generated OTP through 2Factor's SMS API. There is no paid-provider fallback: when the trial credits are exhausted or 2Factor rejects a request, the endpoint returns `503 Service Unavailable` and removes the unsent OTP record.

```bash
export MONGODB_URI='mongodb://localhost:27017/jalkrantikus'
export JWT_SECRET="$(openssl rand -base64 48)"
export TWO_FACTOR_API_KEY='your-2factor-trial-api-key'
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

MongoDB automatically creates a unique index on `users.mobileNumber`, a lookup index on `otp_verifications.mobileNumber`, and a TTL index on `otp_verifications.expiresAt`. OTP data is separate from users. New issuance invalidates the prior active OTP; BCrypt stores only salted hashes; successful/expired/exhausted codes are invalidated. Generation uses `SecureRandom`, resend and verification attempts are limited, timestamps use UTC, and JWT subject is the user ID. The profile request has no user-ID or mobile-number field, so ownership comes exclusively from the verified JWT.

MongoDB's TTL monitor removes expired records asynchronously; application code independently enforces expiry, so an expired OTP can never be used while waiting for deletion. The service serializes OTP operations within one application instance. For horizontally scaled deployment, add an atomic conditional MongoDB update/unique partial-index strategy as part of the deployment design.

## Tests

```bash
JWT_SECRET='a-test-secret-that-is-at-least-thirty-two-bytes' mvn test
```

Unit tests cover secure generation/hashing, success/reuse, expiry, attempt and resend limits, JWT validity/expiry, and authenticated profile ownership. Repository metadata supplies MongoDB indexes; run the application against a disposable MongoDB instance in CI to validate repository/index creation without adding an embedded database technology.
