-- Bootstrap (root): crea la base aislada + usuario dedicado.
CREATE DATABASE IF NOT EXISTS pnkcl_iot
  CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

CREATE USER IF NOT EXISTS 'pnk_iot_user'@'localhost' IDENTIFIED BY 'Pnklot_2026!';
CREATE USER IF NOT EXISTS 'pnk_iot_user'@'127.0.0.1' IDENTIFIED BY 'Pnklot_2026!';

GRANT ALL PRIVILEGES ON pnkcl_iot.* TO 'pnk_iot_user'@'localhost';
GRANT ALL PRIVILEGES ON pnkcl_iot.* TO 'pnk_iot_user'@'127.0.0.1';

FLUSH PRIVILEGES;
