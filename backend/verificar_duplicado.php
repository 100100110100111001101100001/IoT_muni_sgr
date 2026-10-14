<?php
/** Verifica si un usuario o correo ya existen. */
require_once 'config.php';

$usuario = trim($_GET['usuario'] ?? '');
$correo  = trim($_GET['correo'] ?? '');

if ($usuario === '' && $correo === '') {
    responder(['success' => false, 'mensaje' => 'Debe enviar usuario o correo']);
}

$conn = conectar();
$stmt = $conn->prepare("SELECT Usuario, Correo FROM Usuarios WHERE Usuario = ? OR Correo = ?");
$stmt->bind_param('ss', $usuario, $correo);
$stmt->execute();
$res = $stmt->get_result();

$duplicado = false;
$mensaje   = '';
while ($fila = $res->fetch_assoc()) {
    $duplicado = true;
    if ($fila['Usuario'] === $usuario && $usuario !== '') $mensaje = 'El nombre de usuario ya está registrado';
    elseif ($fila['Correo'] === $correo && $correo !== '') $mensaje = 'El correo ya está registrado';
}

responder(['success' => true, 'duplicado' => $duplicado, 'mensaje' => $mensaje]);
