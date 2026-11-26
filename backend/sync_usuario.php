<?php
/** Sincronización idempotente (offline -> MySQL) con control de roles. */
require_once 'config.php';
require_once 'authz.php';

$body   = leerJson();
$uuid   = trim($body['uuid'] ?? '');
$accion = trim($body['accion'] ?? '');
$actorId = (int) ($body['id_usuario'] ?? 0);
$rol = trim($body['rol'] ?? 'operador');
$idDep = isset($body['id_departamento']) ? (int) $body['id_departamento'] : 0;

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

        if ($actorId > 0) {
            $actor = exigirGestor(usuarioActor($conn, $actorId));
            if (esAdmin($actor)) {
                $rol = 'operador';
                $idDep = (int) $actor['IdDepartamento'];
                if ($idDep <= 0) {
                    responder(['success' => false, 'mensaje' => 'Tu cuenta no tiene departamento asignado']);
                }
            } else {
                if ($rol === 'superadmin') {
                    responder(['success' => false, 'mensaje' => 'Ya existe un superadmin único']);
                }
                if (!in_array($rol, ['admin', 'operador'], true)) $rol = 'operador';
                if ($idDep <= 0 || !departamentoExiste($conn, $idDep)) {
                    responder(['success' => false, 'mensaje' => 'Departamento inválido']);
                }
                if ($rol === 'admin' && existeAdminEnDepartamento($conn, $idDep)) {
                    responder(['success' => false, 'mensaje' => 'Ese departamento ya tiene un administrador']);
                }
            }
        } else {
            // Registro público offline: operador sin departamento.
            $rol = 'operador';
            $idDep = 0;
        }

        $check = $conn->prepare("SELECT IdUsu FROM Usuarios WHERE Usuario = ? OR Correo = ?");
        $check->bind_param('ss', $usuario, $correo);
        $check->execute();
        if ($check->get_result()->num_rows > 0) {
            responder(['success' => true, 'mensaje' => 'Usuario ya existe en el servidor', 'duplicado' => true]);
        }

        $hash = password_hash($clave, PASSWORD_DEFAULT);
        $stmt = $conn->prepare(
            "INSERT INTO Usuarios (Nombre, Apellidos, Usuario, Correo, Clave, Rol, IdDepartamento, Estado)
             VALUES (?, ?, ?, ?, ?, ?, NULLIF(?, 0), 'activo')"
        );
        $stmt->bind_param('ssssssi', $nombre, $apellidos, $usuario, $correo, $hash, $rol, $idDep);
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

        $actor = exigirGestor(usuarioActor($conn, $actorId));
        $objetivo = usuarioActor($conn, $id);
        if ($objetivo === null) {
            responder(['success' => false, 'mensaje' => 'Usuario no encontrado']);
        }
        if (!puedeGestionarUsuario($actor, $objetivo)) {
            negar('Solo puedes modificar operadores de tu departamento');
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

        $actor = exigirGestor(usuarioActor($conn, $actorId));
        $objetivo = usuarioActor($conn, $id);
        if ($objetivo === null) {
            responder(['success' => true, 'mensaje' => 'Usuario ya no existe', 'duplicado' => true]);
        }
        if ($id === (int) $actor['IdUsu']) {
            negar('No puedes eliminar tu propia cuenta');
        }
        if ($objetivo['Rol'] === 'superadmin') {
            negar('No se puede eliminar el superadmin único');
        }
        if (!puedeGestionarUsuario($actor, $objetivo)) {
            negar('Solo puedes eliminar operadores de tu departamento');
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
