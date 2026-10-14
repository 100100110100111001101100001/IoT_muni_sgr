-- Rollback (root): elimina solo pnkcl_iot y su usuario.
DROP USER IF EXISTS 'pnk_iot_user'@'localhost';
DROP USER IF EXISTS 'pnk_iot_user'@'127.0.0.1';
DROP DATABASE IF EXISTS pnkcl_iot;
FLUSH PRIVILEGES;
