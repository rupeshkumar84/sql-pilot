-- Run as MySQL root.  Creates the database and the two accounts.
-- CHANGE THE PASSWORDS for any real deployment (and update backend/.env).

CREATE DATABASE IF NOT EXISTS nl2sql_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- Application account: stores query history (full rights on this database only)
CREATE USER IF NOT EXISTS 'nl2sql_app'@'localhost' IDENTIFIED BY 'App@12345';
GRANT ALL PRIVILEGES ON nl2sql_db.* TO 'nl2sql_app'@'localhost';

-- Dedicated READ-ONLY account: the ONLY account that executes generated SQL.
-- Table-level SELECT grants are added in 02_schema.sql (query_history is NOT readable by it).
CREATE USER IF NOT EXISTS 'nl2sql_readonly'@'localhost' IDENTIFIED BY 'ReadOnly@12345';

FLUSH PRIVILEGES;
