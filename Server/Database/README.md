# PostgreSQL Database — Radar System

This folder contains the PostgreSQL scripts for the Radar System.

## Database design

The database is named `radar_db` and contains four tables:

- `users`: application accounts. Store password hashes, never plain-text passwords.
- `radars`: radar identity, IP address, and optional administrator.
- `radar_settings`: current settings for each radar, stored as JSONB.
- `radar_last_scan`: only the latest scan result for each radar, stored as JSONB.

The JSONB structures shared by the C server and Spring Boot API are:

- `radar_settings.settings`: `{"robotCoverage":50,"motorSweepDegrees":90,"sensitivityCm":80}`
- `radar_last_scan.result`: `{"distanceCm":35.5,"angleDegrees":90}`

The C server should store distance in centimetres and angle in degrees (0–180), matching the API contract.
`radar_last_scan.scanned_at` stores the scan time. The table stores only the latest scan per radar.

## Application roles

- `c_server`: used by the C server.
- `spring_server`: used by the Java Spring Boot server.

Each role receives only the permissions required by its service. The C server registers radar devices and
creates their initial settings row. Spring Boot can update only `radars.admin_id` in the `radars` table and
update settings for radars assigned to the authenticated user.

## Initial setup on a new database

Run these steps as a PostgreSQL administrator (for example, `postgres`).

1. Create the database if it does not exist:

   ```sql
   CREATE DATABASE radar_db;
   ```

2. Connect to it in `psql`:

   ```text
   \c radar_db
   ```

3. Create the application roles:

   ```text
   \i 'path/to/roles.sql'
   ```

4. Set each role's password interactively in `psql`:

   ```text
   \password c_server
   \password spring_server
   ```

5. Create the tables:

   ```text
   \i 'path/to/schema.sql'
   ```

6. Apply permissions:

   ```text
   \i 'path/to/permissions.sql'
   ```

7. Verify:

   ```text
   \dt
   \du
   \dp
   ```

Adjust file paths to the location where you cloned this repository.

## Security

- Never commit database passwords, secret connection strings, or real `.env` files.
- Never commit a live PostgreSQL data directory or a backup containing real user data.
- Keep passwords in local environment variables or an approved secrets manager.
- Store only password hashes in `users.password_hash`.
- Restrict PostgreSQL network access to authorized application servers.

## Existing developer database

If `radar_db` is already created and configured, do **not** rerun `schema.sql` on that same database: its tables already exist. These scripts document and reproduce the initial setup on a fresh database.

## Client API ownership

- Clients call Spring Boot over REST; they never connect directly to PostgreSQL.
- Spring Boot authenticates users using `users.password_hash` and scopes radar access through `radars.admin_id`.
- The Android app can claim an unassigned C-registered radar; Spring Boot does not create device records.
- Settings are per radar and use `/api/radars/{id}/settings`.

## Scope

This folder documents the schema and database-level role permissions. Network configuration, firewall rules, backup/restore procedures, sample data, and application connection settings are separate tasks.
