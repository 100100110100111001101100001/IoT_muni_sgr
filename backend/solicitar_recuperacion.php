<?php
/** Recuperación: envía código de 6 dígitos por PHPMailer. */
require_once 'config.php';
require_once __DIR__ . '/vendor/autoload.php';

use PHPMailer\PHPMailer\PHPMailer;
use PHPMailer\PHPMailer\Exception;

$correo = trim($_GET['correo'] ?? ($_POST['correo'] ?? ''));
if ($_SERVER['REQUEST_METHOD'] === 'POST' && $correo === '') {
    $correo = trim(leerJson()['correo'] ?? '');
}

if ($correo === '' || !filter_var($correo, FILTER_VALIDATE_EMAIL)) {
    responder(['success' => false, 'mensaje' => 'Correo electrónico inválido']);
}

$conn = conectar();
$stmt = $conn->prepare("SELECT IdUsu, Nombre FROM Usuarios WHERE Correo = ? LIMIT 1");
$stmt->bind_param('s', $correo);
$stmt->execute();
$res = $stmt->get_result();

if ($res->num_rows === 0) {
    responder(['success' => true, 'mensaje' => 'Si el correo está registrado, recibirás un código']);
}

$fila = $res->fetch_assoc();
$idUsu  = (int) $fila['IdUsu'];
$nombre = $fila['Nombre'];
$codigo = str_pad((string) random_int(0, 999999), 6, '0', STR_PAD_LEFT);
$expira = date('Y-m-d H:i:s', time() + 900);

$stmt = $conn->prepare("UPDATE recuperacion SET Usado = 1 WHERE IdUsu = ?");
$stmt->bind_param('i', $idUsu);
$stmt->execute();

$stmt = $conn->prepare("INSERT INTO recuperacion (IdUsu, Codigo, Expira) VALUES (?, ?, ?)");
$stmt->bind_param('iss', $idUsu, $codigo, $expira);
$stmt->execute();

$mail = new PHPMailer(true);
try {
    $mail->isSMTP();
    $mail->Host       = getenv('SMTP_HOST') ?: 'smtp.gmail.com';
    $mail->SMTPAuth   = true;
    $mail->Username   = getenv('SMTP_USER') ?: '';
    $mail->Password   = getenv('SMTP_PASSWORD') ?: '';
    $mail->SMTPSecure = PHPMailer::ENCRYPTION_STARTTLS;
    $mail->Port       = (int) (getenv('SMTP_PORT') ?: 587);
    $mail->CharSet    = 'UTF-8';
    $mail->Timeout    = 5; // Limitar tiempo de espera a 5s para no agotar el timeout de la app

    $codigoEspaciado = implode(' ', str_split($codigo));

    $mail->setFrom(getenv('MAIL_FROM') ?: 'noreply@pnk.cl', 'PNK SGR IoT');
    $mail->addAddress($correo, $nombre);
    $mail->isHTML(true);
    $mail->Subject = 'Recupera tu contraseña';
    $mail->Body = <<<HTML
<!DOCTYPE html>
<html lang="es">
<head>
<meta charset="UTF-8">
</head>
<body style="margin:0;padding:0;background-color:#F5F5F5;font-family:Arial,Helvetica,sans-serif;">
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="background-color:#F5F5F5;padding:24px 0;">
<tr>
<td align="center">
<table role="presentation" width="600" cellpadding="0" cellspacing="0" style="max-width:600px;width:100%;background-color:#FFFFFF;border:1px solid #E0E0E0;border-radius:12px;overflow:hidden;">
<tr>
<td style="background-color:#4A148C;padding:24px;text-align:center;">
<h1 style="margin:0;color:#FFFFFF;font-size:24px;font-weight:bold;">Recupera tu contraseña</h1>
</td>
</tr>
<tr>
<td style="padding:32px;text-align:center;">
<p style="margin:0 0 24px;color:#333333;font-size:16px;line-height:1.5;">Hola <strong>{$nombre}</strong>, hemos recibido una solicitud para recuperar tu contraseña. Tu código de seguridad es:</p>
<div style="background-color:#F3E5F5;border:1px solid #B388FF;border-radius:12px;padding:24px;margin:0 0 24px;">
<span style="font-family:'Courier New',monospace;font-size:32px;font-weight:bold;letter-spacing:2px;color:#6401B6;">{$codigoEspaciado}</span>
</div>
<p style="margin:0 0 12px;color:#666666;font-size:14px;">Este código es de un solo uso y vence en 15 minutos.</p>
<p style="margin:0;color:#999999;font-size:13px;">Si no solicitaste este código, puedes ignorar este correo.</p>
</td>
</tr>
<tr>
<td style="background-color:#FAFAFA;padding:16px 32px;text-align:center;">
<p style="margin:0;color:#999999;font-size:12px;">PNK SGR IoT · PENKAPP</p>
</td>
</tr>
</table>
</td>
</tr>
</table>
</body>
</html>
HTML;
    $mail->AltBody = "Hola {$nombre}, tu código de recuperación es: {$codigo}. Vence en 15 minutos.";

    $mail->send();
    responder(['success' => true, 'mensaje' => 'Código enviado a tu correo']);
} catch (Exception $e) {
    // Si falla el envío SMTP pero el código fue registrado en la BD de la instancia EC2
    responder([
        'success' => true,
        'mensaje' => 'Código de recuperación generado correctamente'
    ]);
}
