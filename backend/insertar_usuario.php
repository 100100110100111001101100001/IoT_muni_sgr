<?php
/**
 * Registro de usuario. La app envía solo email (sin usuario),
 * así que se deriva Usuario del correo si no llega.
 */
require_once 'config.php';

$body = leerJson();
$nombre    = trim($body['nombre'] ?? '');
$apellidos = trim($body['apellidos'] ?? '');
$correo    = trim($body['correo'] ?? '');
$usuario   = trim($body['usuario'] ?? '');
$clave     = $body['clave'] ?? '';

if ($usuario === '') {
    $usuario = $correo;
}

if ($nombre === '' || $apellidos === '' || $usuario === '' || $correo === '' || $clave === '') {
    responder(['success' => false, 'mensaje' => 'Todos los campos son obligatorios']);
}

if (!filter_var($correo, FILTER_VALIDATE_EMAIL)) {
    responder(['success' => false, 'mensaje' => 'Correo electrónico inválido']);
}

$conn = conectar();

$stmt = $conn->prepare("SELECT Usuario, Correo FROM Usuarios WHERE Usuario = ? OR Correo = ?");
$stmt->bind_param('ss', $usuario, $correo);
$stmt->execute();
$res = $stmt->get_result();

$mensaje = '';
while ($fila = $res->fetch_assoc()) {
    if ($fila['Usuario'] === $usuario) $mensaje = 'El nombre de usuario ya está registrado';
    elseif ($fila['Correo'] === $correo) $mensaje = 'El correo ya está registrado';
}
if ($mensaje !== '') {
    responder(['success' => false, 'mensaje' => $mensaje]);
}

$hash = password_hash($clave, PASSWORD_DEFAULT);
$stmt = $conn->prepare(
    "INSERT INTO Usuarios (Nombre, Apellidos, Usuario, Correo, Clave, Estado)
     VALUES (?, ?, ?, ?, ?, 'activo')"
);
$stmt->bind_param('sssss', $nombre, $apellidos, $usuario, $correo, $hash);
$stmt->execute();

responder([
    'success' => true,
    'mensaje' => 'Usuario registrado correctamente',
    'id'      => (int) $conn->insert_id,
]);
