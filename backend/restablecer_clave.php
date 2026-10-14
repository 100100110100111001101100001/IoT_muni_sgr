<?php
/** Restablece la clave con un código válido. */
require_once 'config.php';

$body   = leerJson();
$correo = trim($body['correo'] ?? '');
$codigo = trim($body['codigo'] ?? '');
$clave  = $body['clave'] ?? '';

if ($correo === '' || $codigo === '' || $clave === '') {
    responder(['success' => false, 'mensaje' => 'Datos incompletos']);
}

$conn = conectar();
$stmt = $conn->prepare(
    "SELECT r.IdUsu
     FROM recuperacion r
     JOIN Usuarios u ON u.IdUsu = r.IdUsu
     WHERE u.Correo = ? AND r.Codigo = ? AND r.Usado = 0 AND r.Expira > NOW()
     ORDER BY r.IdRec DESC LIMIT 1"
);
$stmt->bind_param('ss', $correo, $codigo);
$stmt->execute();
$res = $stmt->get_result();

if ($res->num_rows === 0) {
    responder(['success' => false, 'mensaje' => 'Código inválido o expirado']);
}

$idUsu = (int) $res->fetch_assoc()['IdUsu'];
$hash = password_hash($clave, PASSWORD_DEFAULT);

$stmt = $conn->prepare("UPDATE Usuarios SET Clave = ?, Estado = 'activo' WHERE IdUsu = ?");
$stmt->bind_param('si', $hash, $idUsu);
$stmt->execute();

$stmt = $conn->prepare("UPDATE recuperacion SET Usado = 1 WHERE IdUsu = ?");
$stmt->bind_param('i', $idUsu);
$stmt->execute();

responder(['success' => true, 'mensaje' => 'Contraseña actualizada correctamente']);
