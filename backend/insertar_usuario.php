<?php
/**
 * Registro de usuario con control de roles.
 * - Público (sin id_usuario): crea un operador sin departamento.
 * - Admin: crea operadores dentro de su propio departamento.
 * - Superadmin: crea admins u operadores en el departamento indicado (uno por depto).
 */
require_once 'config.php';
require_once 'authz.php';

$body      = leerJson();
$nombre    = trim($body['nombre'] ?? '');
$apellidos = trim($body['apellidos'] ?? '');
$correo    = trim($body['correo'] ?? '');
$usuario   = trim($body['usuario'] ?? '');
$clave     = $body['clave'] ?? '';
$actorId   = (int) ($body['id_usuario'] ?? 0);
$rol       = trim($body['rol'] ?? 'operador');
$idDep     = isset($body['id_departamento']) ? (int) $body['id_departamento'] : 0;

if ($usuario === '') $usuario = $correo;

if ($nombre === '' || $apellidos === '' || $usuario === '' || $correo === '' || $clave === '') {
    responder(['success' => false, 'mensaje' => 'Todos los campos son obligatorios']);
}
if (!filter_var($correo, FILTER_VALIDATE_EMAIL)) {
    responder(['success' => false, 'mensaje' => 'Correo electrónico inválido']);
}

$conn = conectar();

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
            responder(['success' => false, 'mensaje' => 'Selecciona un departamento válido']);
        }
        if ($rol === 'admin' && existeAdminEnDepartamento($conn, $idDep)) {
            responder(['success' => false, 'mensaje' => 'Ese departamento ya tiene un administrador']);
        }
    }
} else {
    // Registro público: siempre operador (solo observación), sin departamento.
    $rol = 'operador';
    $idDep = 0;
}

// Duplicados de usuario/correo
$stmt = $conn->prepare("SELECT Usuario, Correo FROM Usuarios WHERE Usuario = ? OR Correo = ?");
$stmt->bind_param('ss', $usuario, $correo);
$stmt->execute();
$res = $stmt->get_result();
while ($fila = $res->fetch_assoc()) {
    if ($fila['Usuario'] === $usuario) {
        responder(['success' => false, 'mensaje' => 'El nombre de usuario ya está registrado']);
    }
    if ($fila['Correo'] === $correo) {
        responder(['success' => false, 'mensaje' => 'El correo ya está registrado']);
    }
}

$hash = password_hash($clave, PASSWORD_DEFAULT);
$stmt = $conn->prepare(
    "INSERT INTO Usuarios (Nombre, Apellidos, Usuario, Correo, Clave, Rol, IdDepartamento, Estado)
     VALUES (?, ?, ?, ?, ?, ?, NULLIF(?, 0), 'activo')"
);
$stmt->bind_param('ssssssi', $nombre, $apellidos, $usuario, $correo, $hash, $rol, $idDep);

try {
    $stmt->execute();
} catch (Throwable $e) {
    responder(['success' => false, 'mensaje' => 'No se pudo registrar: ' . $e->getMessage()]);
}

responder([
    'success' => true,
    'mensaje' => 'Usuario registrado correctamente',
    'id'      => (int) $conn->insert_id,
    'rol'     => $rol,
    'id_departamento' => $idDep > 0 ? $idDep : null,
]);
