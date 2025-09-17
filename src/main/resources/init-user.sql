-- Create the metering_user with the correct password if it doesn't exist
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'metering_user') THEN
        CREATE USER metering_user WITH PASSWORD 'secret';
    END IF;
END
$$;

-- Grant all privileges on the metering database
GRANT ALL PRIVILEGES ON DATABASE metering TO metering_user;

-- Create the public schema if it doesn't exist
CREATE SCHEMA IF NOT EXISTS public;

-- Grant privileges on the public schema
GRANT USAGE ON SCHEMA public TO metering_user;
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO metering_user;
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO metering_user;

-- Make sure future tables and sequences are accessible
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL PRIVILEGES ON TABLES TO metering_user;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL PRIVILEGES ON SEQUENCES TO metering_user;
