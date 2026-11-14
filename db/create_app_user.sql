-- =============================================================
--  Study Assistant - dedicated MySQL user (least privilege)
--
--  Run this ONCE as a MySQL administrator (for example root):
--
--      mysql -u root -p < db/create_app_user.sql
--
--  BEFORE running: replace the placeholder password below with a
--  strong password of your own. Do not commit your edited copy.
--
--  Then sign in to Study Assistant as 'studybuddy' with that
--  password instead of root. The app creates the study_assistant
--  database, tables, view, indexes and trigger by itself on first
--  start, so this script must NOT create the database: the app
--  loads the sample data only when the database is brand new.
-- =============================================================

CREATE USER IF NOT EXISTS 'studybuddy'@'localhost'
    IDENTIFIED BY 'REPLACE_WITH_A_STRONG_PASSWORD';

-- Everything is limited to the study_assistant schema.
--   SELECT, INSERT, UPDATE, DELETE  everyday use
--   CREATE                          create the database and its tables
--   REFERENCES                      foreign keys between the tables
--   INDEX                           CREATE INDEX at start-up
--   CREATE VIEW, DROP               CREATE OR REPLACE VIEW deck_progress
--   TRIGGER                         trg_chk_session_active
-- No global privileges, no GRANT OPTION, no access to other schemas.
GRANT SELECT, INSERT, UPDATE, DELETE,
      CREATE, REFERENCES, INDEX,
      CREATE VIEW, DROP,
      TRIGGER
    ON `study_assistant`.*
    TO 'studybuddy'@'localhost';

-- MySQL 8 has binary logging switched on by default. With it on, a
-- user without SUPER cannot create a trigger (error 1419) unless this
-- server setting is enabled. The app re-creates its trigger on every
-- start, so the dedicated user needs it. On a single-PC install with
-- no replication this is safe. If your server has binary logging
-- off (SELECT @@log_bin; returns 0) you can delete this line.
-- WARNING: this setting is server-wide and persistent. On a shared or
-- replicated MySQL server, delete this line and ask the server
-- administrator instead.
SET PERSIST log_bin_trust_function_creators = 1;

-- To check the result:
--     SHOW GRANTS FOR 'studybuddy'@'localhost';
-- To undo everything:
--     DROP USER 'studybuddy'@'localhost';
--     SET PERSIST log_bin_trust_function_creators = 0;
