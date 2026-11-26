<?php
/**
 * Modificación de usuario con control de roles.
 * - Admin: solo operadores de su departamento (no cambia rol ni departamento).
 * - Superadmin: puede cambiar rol y departamento, respetando unicidad.
 */
require_once 'config.php';
require_once 'authz.php';

$body      = leerJson();
$actorId   = (int) ($body['id_usuario'] ?? 0);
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
$actor = exigirGestor(usuarioActor($conn, $actorId));
$objetivo = usuarioActor($conn, $id);
if ($objetivo === null) {
    responder(['success' => false, 'mensaje' => 'Usuario no encontrado']);
}
if (!puedeGestionarUsuario($actor, $objetivo)) {
    negar('Solo puedes modificar operadores de tu departamento');
}

$nuevoRol = $objetivo['Rol'];
$nuevoDep = $objetivo['IdDepartamento'] !== null ? (int) $objetivo['IdDepartamento'] : 0;

if (esSuperadmin($actor)) {
    if ($objetivo['Rol'] === 'superadmin') {
        // El superadmin único no se puede degradar ni mover.
        $nuevoRol = 'superadmin';
        $nuevoDep = 0;
    } else {
        if (isset($body['rol']) && $body['rol'] !== '') {
            $nuevoRol = trim($body['rol']);
        }
        if (array_key_exists('id_departamento', $body)) {
            $nuevoDep = (int) $body['id_departamento'];
        }
        if ($nuevoRol === 'superadmin') {
            responder(['success' => false, 'mensaje' => 'Ya existe un superadmin único']);
        }
        if (!in_array($nuevoRol, ['admin', 'operador'], true)) {
            responder(['success' => false, 'mensaje' => 'Rol inválido']);
        }
        if ($nuevoDep <= 0 || !departamentoExiste($conn, $nuevoDep)) {
            responder(['success' => false, 'mensaje' => 'Departamento inválido']);
        }
        if ($nuevoRol === 'admin' && existeAdminEnDepartamento($conn, $nuevoDep, $id)) {
            responder(['success' => false, 'mensaje' => 'Ese departamento ya tiene un administrador']);
        }
    }
}

$stmt = $conn->prepare(
    "UPDATE Usuarios
     SET Nombre = ?, Apellidos = ?, Correo = ?, Rol = ?, IdDepartamento = NULLIF(?, 0)
     WHERE IdUsu = ?"
);
$stmt->bind_param('ssssii', $nombre, $apellidos, $correo, $nuevoRol, $nuevoDep, $id);

try {
    $stmt->execute();
} catch (Throwable $e) {
    responder(['success' => false, 'mensaje' => 'No se pudo actualizar: ' . $e->getMessage()]);
}

responder(['success' => true, 'mensaje' => 'Usuario actualizado correctamente']);
