# Radar Spring Boot API

This service is the shared REST backend for the Android app and the future web client. It runs separately
from the C device server and uses PostgreSQL through the least-privilege `spring_server` role.

## Implemented API

| Method | Route | Access |
| --- | --- | --- |
| `GET` | `/api/status` | Public; checks the database connection |
| `POST` | `/api/auth/login` | Public; returns a short-lived JWT bearer token |
| `GET` | `/api/radars` | Authenticated; lists only radars owned by the caller |
| `GET` | `/api/radars/available-to-claim` | Authenticated; lists C-registered radars without an admin |
| `PUT` | `/api/radars/{id}/claim` | Authenticated; atomically assigns an unowned radar to the caller |
| `GET` | `/api/radars/{id}/reading` | Authenticated owner only; latest scan |
| `GET` | `/api/radars/{id}/settings` | Authenticated owner only |
| `PUT` | `/api/radars/{id}/settings` | Authenticated owner only |

Spring Boot deliberately has no radar-creation endpoint. The C server registers devices. The claim endpoint
only changes `radars.admin_id`, which is the one radar column granted to `spring_server`. New application
users are not publicly self-registering; the initial account is created from private environment variables.

Successful login returns:

```json
{
  "accessToken": "<signed token>",
  "tokenType": "Bearer",
  "expiresIn": 1800
}
```

Send the token as `Authorization: Bearer <accessToken>` on every protected request. Tokens are stateless and
expire after 30 minutes by default. Logout clears the mobile app's in-memory token; an already issued token
remains usable until expiry.

Settings use the existing `radar_settings.settings` JSONB row:

```json
{"robotCoverage":50,"motorSweepDegrees":90,"sensitivityCm":80}
```

The C server creates this row when it registers a radar. Spring Boot updates, but does not insert, settings.
Readings use `radar_last_scan.result` with `distanceCm` and `angleDegrees`; the C server must normalize
hardware units before storing them. There is no durable scan history table.

## Build

The project uses the Gradle wrapper and Java 17+ (Java 21 is recommended for the Ubuntu VM).

```bash
bash ./gradlew test
bash ./gradlew bootJar
```

## Run on Ubuntu

The PostgreSQL database, schema, roles, and grants must already be configured as described in
`Database/README.md`. PostgreSQL stays on loopback; the API binds to all VM interfaces on port 8080 by
default so clients on the permitted LAN can reach it.

From `Server/`, set the database password and token-signing key in the shell without committing them:

```bash
export DB_HOST=127.0.0.1
export DB_PORT=5432
export DB_NAME=radar_db
export DB_USERNAME=spring_server
read -rsp 'spring_server database password: ' DB_PASSWORD; echo
export DB_PASSWORD
export JWT_SECRET_BASE64="$(openssl rand -base64 32)"
export BOOTSTRAP_ADMIN_USERNAME=your-admin-name
read -rsp 'Initial application admin password: ' BOOTSTRAP_ADMIN_PASSWORD; echo
export BOOTSTRAP_ADMIN_PASSWORD
```

Then start the API:

```bash
bash ./gradlew bootRun
```

`BOOTSTRAP_ADMIN_USERNAME` and `BOOTSTRAP_ADMIN_PASSWORD` must both be set or both omitted. The account is
inserted only if that username does not already exist. Restarting the service never overwrites an existing
password. The bootstrap account is not a global administrator: it can access only radars assigned to its
`users.id` in `radars.admin_id`.

For a web client hosted on another origin, set `CORS_ALLOWED_ORIGINS` to a comma-separated allowlist of
exact origins. Leave it empty for native Android clients. Do not use wildcard origins with credentials.

### Optional systemd service

After building the JAR, install it with a dedicated OS account and a root-owned environment file:

```bash
sudo useradd --system --no-create-home --shell /usr/sbin/nologin radarapp
sudo install -d -o root -g root -m 755 /opt/radar-server
sudo install -o root -g root -m 644 build/libs/radar-server-0.1.0.jar /opt/radar-server/radar-server.jar
sudo install -o root -g root -m 600 /dev/null /etc/radar-server.env
sudoedit /etc/radar-server.env
```

Set `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET_BASE64`,
`BOOTSTRAP_ADMIN_USERNAME`, and `BOOTSTRAP_ADMIN_PASSWORD` in the environment file. Set
`BOOTSTRAP_ADMIN_USERNAME` and `BOOTSTRAP_ADMIN_PASSWORD` only on the first bootstrap if the account does
not yet exist. Use the same `JWT_SECRET_BASE64` across restarts or existing tokens will stop validating.

Install and start the service:

```bash
sudo install -o root -g root -m 644 deploy/radar-server.service /etc/systemd/system/radar-server.service
sudo systemctl daemon-reload
sudo systemctl enable --now radar-server
sudo systemctl status radar-server
```

## Network and production notes

- Use `http://<VM-LAN-IP>:8080` only for local development on a trusted network.
- In the Android app's backend dialog, enter the current VM address (currently
  `http://192.168.110.222:8080`); this can change until a DHCP reservation is configured.
- Restrict the API port to the client LAN. Do not expose PostgreSQL port 5432 to clients.
- Use HTTPS for credentials and bearer tokens outside isolated development. Do not deploy the current
  Android cleartext-HTTP setting to production.
- Configure secrets through a protected service environment or secrets manager, not source control.
- Add login throttling, operational monitoring, backup/restore, and a controlled account-provisioning
  procedure before production use.

## Local API smoke test

With the service running, status should return `{"status":"UP"}`:

```bash
curl http://127.0.0.1:8080/api/status
```
