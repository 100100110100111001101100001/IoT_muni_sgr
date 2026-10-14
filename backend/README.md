# Backend PNK SGR IoT — PHP + MySQL

API REST en PHP para la app Android. Usa `mysqli` con consultas preparadas y responde
siempre HTTP 200 con un flag `success` (simplifica el consumo desde Volley).

## Puesta en marcha

1. Crear BD + usuario (una vez): `sudo mysql < bootstrap.sql`.
2. Crear tablas: `mysql -u pnk_iot_user -p pnkcl_iot < schema.sql` (o reusar la BD ya creada).
3. PHPMailer: `composer install`.
4. Publicar la carpeta en Apache (`/var/www/html/iot/`) y configurar SMTP en `config.php`
   (variables `SMTP_HOST`, `SMTP_USER`, `SMTP_PASSWORD`, `MAIL_FROM`).

## Endpoints

| Archivo | Uso |
|---|---|
| `apiconsultausu.php` | Login (usuario/correo + clave, valida Estado) |
| `consulta.php` | Listar usuarios |
| `insertar_usuario.php` | Registrar (deriva Usuario del correo si no llega) |
| `actualizar_usuario.php` | Modificar |
| `eliminar_usuario.php` | Eliminar |
| `verificar_duplicado.php` | Chequear duplicado |
| `solicitar_recuperacion.php` | Enviar código (PHPMailer) |
| `restablecer_clave.php` | Validar código y cambiar clave |
| `consulta_sensores.php` | Lecturas de sensores |
| `sync_usuario.php` | Sincronización idempotente |

Rollback: `sudo mysql < rollback.sql`.
