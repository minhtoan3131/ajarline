-- Runs once, as the superuser, when the data volume is empty.
-- The application role is not a superuser. Its password comes from AJARLINE_DB_PASSWORD.

\getenv app_password AJARLINE_DB_PASSWORD

CREATE ROLE ajarline LOGIN PASSWORD :'app_password';
CREATE DATABASE ajarline OWNER ajarline;

\connect ajarline

-- vector is not a trusted extension, so only the superuser can create it.
CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS unaccent;
