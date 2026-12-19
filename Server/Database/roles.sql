-- Create application login roles if they do not exist.
-- No passwords are stored in this file.
-- After running this script in psql, set passwords interactively:
--   \password c_server
--   \password spring_server

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'c_server') THEN
        CREATE ROLE c_server WITH LOGIN;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'spring_server') THEN
        CREATE ROLE spring_server WITH LOGIN;
    END IF;
END
$$;
