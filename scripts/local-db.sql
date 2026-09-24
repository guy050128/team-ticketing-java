CREATE DATABASE IF NOT EXISTS ticketing_local
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'ticketing_local'@'127.0.0.1'
  IDENTIFIED BY 'ticketing_local_dev_2026';
CREATE USER IF NOT EXISTS 'ticketing_local'@'localhost'
  IDENTIFIED BY 'ticketing_local_dev_2026';

GRANT ALL PRIVILEGES ON ticketing_local.* TO 'ticketing_local'@'127.0.0.1';
GRANT ALL PRIVILEGES ON ticketing_local.* TO 'ticketing_local'@'localhost';
