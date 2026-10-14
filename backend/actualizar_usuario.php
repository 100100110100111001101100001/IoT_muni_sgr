<?php
/** Modificación de usuario. */
require_once 'config.php';

$body = leerJson();
$id        = (int) ($body['id'] ?? 0);
$nombre    = trim($body['nombre'] ?? '');
$apellidos = trim($body['apellidos'] ?? '');
$correo    = trim($body['correo'] ?? '');

if ($id <= 0 || $nombre === '' || $apellidos === '' || $correo === '') {
    responder(['success' => false, 'mensaje' => 'Datos incompletos']);
}

if (!filter_var($correo, FILTER_VALIDATE_EMAIL)) {
    responder(['success' => false, 'mensaje' => 'Correo electrónico inválido']);
}

$conn = conectar();
$stmt = $conn->prepare("UPDATE Usuarios SET Nombre = ?, Apellidos = ?, Correo = ? WHERE IdUsu = ?");
$stmt->bind_param('sssi', $nombre, $apellidos, $correo, $id);
$stmt->execute();

responder(['success' => true, 'mensaje' => 'Usuario actualizado correctamente']);
