-- Least-privilege permissions for the Radar System.
-- Run as PostgreSQL administrator, connected to radar_db.

GRANT USAGE ON SCHEMA public TO c_server;
GRANT USAGE ON SCHEMA public TO spring_server;

-- C server
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE radars TO c_server;
GRANT SELECT, INSERT ON TABLE radar_settings TO c_server;
GRANT SELECT, INSERT, UPDATE ON TABLE radar_last_scan TO c_server;
GRANT USAGE, SELECT ON SEQUENCE radars_id_seq TO c_server;

-- Spring Boot server
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE users TO spring_server;
GRANT SELECT ON TABLE radars TO spring_server;
GRANT UPDATE (admin_id) ON TABLE radars TO spring_server;
GRANT SELECT, UPDATE ON TABLE radar_settings TO spring_server;
GRANT SELECT ON TABLE radar_last_scan TO spring_server;
GRANT USAGE, SELECT ON SEQUENCE users_id_seq TO spring_server;

-- Remove an unnecessary sequence permission if previously granted broadly.
REVOKE ALL ON SEQUENCE users_id_seq FROM c_server;
