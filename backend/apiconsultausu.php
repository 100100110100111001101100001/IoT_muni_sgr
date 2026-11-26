<?php
/**
 * Inicio de sesión: valida Usuario/Correo + Clave y devuelve el rol y departamento.
 */
require_once 'config.php';

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $body = leerJson();
    $usuario = trim($body['usuario'] ?? '');
    $clave   = $body['clave'] ?? '';
} else {
    $usuario = trim($_GET['usuario'] ?? '');
    $clave   = $_GET['clave'] ?? '';
}

if ($usuario === '' || $clave === '') {
    responder(['success' => false, 'mensaje' => 'Usuario y clave son obligatorios']);
}

$conn = conectar();
$stmt = $conn->prepare(
    "SELECT u.IdUsu, u.Nombre, u.Apellidos, u.Usuario, u.Correo, u.Clave, u.Estado, u.Dispositivo,
            u.Rol, u.IdDepartamento, d.Numero AS DepNumero, d.Torre AS DepTorre
     FROM Usuarios u
     LEFT JOIN Departamentos d ON d.IdDep = u.IdDepartamento
     WHERE u.Usuario = ? OR u.Correo = ? LIMIT 1"
);
$stmt->bind_param('ss', $usuario, $usuario);
$stmt->execute();
$res = $stmt->get_result();

if ($res->num_rows === 0) {
    responder(['success' => false, 'mensaje' => 'Credenciales inválidas']);
}

$fila = $res->fetch_assoc();

if ($fila['Estado'] === 'bloqueado') {
    responder(['success' => false, 'mensaje' => 'Cuenta bloqueada', 'bloqueado' => true]);
}

if (!password_verify($clave, $fila['Clave'])) {
    responder(['success' => false, 'mensaje' => 'Credenciales inválidas']);
}

$idDep = $fila['IdDepartamento'] !== null ? (int) $fila['IdDepartamento'] : null;
$departamento = null;
if ($idDep !== null) {
    $departamento = 'Torre ' . $fila['DepTorre'] . ' · Depto ' . $fila['DepNumero'];
}

responder([
    'success' => true,
    'mensaje' => 'Inicio de sesión correcto',
    'usuario' => [
        'id'              => (int) $fila['IdUsu'],
        'nombre'          => $fila['Nombre'],
        'apellidos'       => $fila['Apellidos'],
        'usuario'         => $fila['Usuario'],
        'correo'          => $fila['Correo'],
        'dispositivo'     => $fila['Dispositivo'],
        'rol'             => $fila['Rol'],
        'id_departamento' => $idDep,
        'departamento'    => $departamento,
    ],
]);
