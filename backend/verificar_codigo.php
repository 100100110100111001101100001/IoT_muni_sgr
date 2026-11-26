<?php
/** Verifica un código de recuperación ANTES de permitir el cambio de clave. */
require_once 'config.php';

$body   = leerJson();
$correo = trim($body['correo'] ?? ($_GET['correo'] ?? ''));
$codigo = trim($body['codigo'] ?? ($_GET['codigo'] ?? ''));

if ($correo === '' || $codigo === '') {
    responder(['success' => false, 'mensaje' => 'Datos incompletos']);
}

$conn = conectar();
$stmt = $conn->prepare(
    "SELECT r.IdRec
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

// Importante: aquí NO se marca como usado. El consumo ocurre en restablecer_clave.php,
// de modo que el código sigue siendo válido para el paso final del cambio de clave.
responder(['success' => true, 'mensaje' => 'Código verificado correctamente']);
