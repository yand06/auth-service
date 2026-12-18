# auth-service

Authentication and user management service: issues JWTs, manages users, and publishes audit events.

## Stack

- Java 21
- Spring Boot 3.5.16
- PostgreSQL (JPA)
- Redis (blacklist and token data)
- Kafka (audit events)
- Port 8081
- Package root `com.laawe.purchasing.auth`

## Responsibilities

- Login, logout and token refresh
- User registration
- Profile retrieval and updates
- Change password
- List users
- Issues its own JWT
- Writes audit events to the Kafka topic `system-audit-logs`

## Endpoints

Base path `/api/v1/auth`:

- `/user/login`
- `/user/register`
- `/user/logout`
- `/user/refresh-token`
- `/user/me`
- `/user/me/change-password`
- `/user`

## Run

```powershell
.\mvnw.cmd spring-boot:run
```

Tests need Docker running. Integration tests start Postgres, Redis and Kafka automatically with Testcontainers:

```powershell
.\mvnw.cmd test
```

## Configuration

| Variable | Required |
|---|---|
| `DATABASE_URL` | yes |
| `DATABASE_USERNAME` | yes |
| `DATABASE_PASSWORD` | yes |
| `REDIS_HOST` | yes |
| `REDIS_PORT` | yes |
| `LAAWE_BOOTSTRAP_KFK_SERVER` | yes |
| `LAAWE_AUTH_CONSUMER_GROUP` | yes |
| `JWT_SECRET` | yes |

## Dependencies

Depends on `purchasing-common` 1.0.0, resolved from the [JitPack](https://jitpack.io) repository.
