<?php
/** Sincronización idempotente (offline -> MySQL). */
require_once 'config.php';

$body   = leerJson();
$uuid   = trim($body['uuid'] ?? '');
$accion = trim($body['accion'] ?? '');

if ($uuid === '' || !in_array($accion, ['insert', 'update', 'delete'], true)) {
    responder(['success' => false, 'mensaje' => 'Datos incompletos o acción inválida']);
}

$conn = conectar();

$stmt = $conn->prepare("SELECT IdSinc FROM sincronizacion WHERE UuidCliente = ?");
$stmt->bind_param('s', $uuid);
$stmt->execute();
if ($stmt->get_result()->num_rows > 0) {
    responder(['success' => true, 'mensaje' => 'Registro ya sincronizado', 'duplicado' => true]);
}

$idRegistro = null;

switch ($accion) {
    case 'insert':
        $nombre    = trim($body['nombre'] ?? '');
        $apellidos = trim($body['apellidos'] ?? '');
        $correo    = trim($body['correo'] ?? '');
        $usuario   = trim($body['usuario'] ?? '');
        $clave     = $body['clave'] ?? '';
        if ($usuario === '') $usuario = $correo;

        if ($nombre === '' || $apellidos === '' || $usuario === '' || $correo === '' || $clave === '') {
            responder(['success' => false, 'mensaje' => 'Datos de inserción incompletos']);
        }

        $check = $conn->prepare("SELECT IdUsu FROM Usuarios WHERE Usuario = ? OR Correo = ?");
        $check->bind_param('ss', $usuario, $correo);
        $check->execute();
        if ($check->get_result()->num_rows > 0) {
            responder(['success' => true, 'mensaje' => 'Usuario ya existe en el servidor', 'duplicado' => true]);
        }

        $hash = password_hash($clave, PASSWORD_DEFAULT);
        $stmt = $conn->prepare(
            "INSERT INTO Usuarios (Nombre, Apellidos, Usuario, Correo, Clave, Estado)
             VALUES (?, ?, ?, ?, ?, 'activo')"
        );
        $stmt->bind_param('sssss', $nombre, $apellidos, $usuario, $correo, $hash);
        $stmt->execute();
        $idRegistro = (int) $conn->insert_id;
        break;

    case 'update':
        $id        = (int) ($body['id'] ?? 0);
        $nombre    = trim($body['nombre'] ?? '');
        $apellidos = trim($body['apellidos'] ?? '');
        $correo    = trim($body['correo'] ?? '');
        if ($id <= 0 || $nombre === '' || $apellidos === '' || $correo === '') {
            responder(['success' => false, 'mensaje' => 'Datos de actualización incompletos']);
        }
        $stmt = $conn->prepare("UPDATE Usuarios SET Nombre = ?, Apellidos = ?, Correo = ? WHERE IdUsu = ?");
        $stmt->bind_param('sssi', $nombre, $apellidos, $correo, $id);
        $stmt->execute();
        $idRegistro = $id;
        break;

    case 'delete':
        $id = (int) ($body['id'] ?? 0);
        if ($id <= 0) {
            responder(['success' => false, 'mensaje' => 'Identificador inválido']);
        }
        $stmt = $conn->prepare("DELETE FROM Usuarios WHERE IdUsu = ?");
        $stmt->bind_param('i', $id);
        $stmt->execute();
        $idRegistro = $id;
        break;
}

$stmt = $conn->prepare(
    "INSERT INTO sincronizacion (UuidCliente, Tabla, IdRegistro, Accion, Estado)
     VALUES (?, 'Usuarios', ?, ?, 'confirmado')"
);
$stmt->bind_param('sis', $uuid, $idRegistro, $accion);
$stmt->execute();

responder(['success' => true, 'mensaje' => 'Registro sincronizado']);
