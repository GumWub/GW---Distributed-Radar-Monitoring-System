-- Radar System - Database schema
-- PostgreSQL 18
-- Execute while connected to radar_db.
-- Initial setup only: run against an empty database.

CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    client_type VARCHAR(10) NOT NULL
        CHECK (client_type IN ('mobile', 'web')),
    created_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE radars (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100),
    ip_address INET NOT NULL UNIQUE,
    admin_id BIGINT REFERENCES users(id) ON DELETE SET NULL
);

CREATE TABLE radar_settings (
    radar_id BIGINT PRIMARY KEY
        REFERENCES radars(id) ON DELETE CASCADE,
    settings JSONB,
    updated_by BIGINT REFERENCES users(id),
    updated_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE radar_last_scan (
    radar_id BIGINT PRIMARY KEY
        REFERENCES radars(id) ON DELETE CASCADE,
    result JSONB,
    scanned_at TIMESTAMPTZ
);
