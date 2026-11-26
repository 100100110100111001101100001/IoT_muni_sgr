<?php
/**
 * Eliminación de usuario con control de roles.
 * - No se puede eliminar al superadmin único ni a uno mismo.
 * - Admin: solo operadores de su departamento.
 * - Superadmin: admins y operadores.
 */
require_once 'config.php';
require_once 'authz.php';

$actorId = 0;
$id = 0;
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $body = leerJson();
    $actorId = (int) ($body['id_usuario'] ?? 0);
    $id = (int) ($body['id'] ?? ($_POST['id'] ?? 0));
} else {
    $actorId = (int) ($_GET['id_usuario'] ?? 0);
    $id = (int) ($_GET['id'] ?? 0);
}

if ($id <= 0) {
    responder(['success' => false, 'mensaje' => 'Identificador inválido']);
}

$conn = conectar();
$actor = exigirGestor(usuarioActor($conn, $actorId));
$objetivo = usuarioActor($conn, $id);
if ($objetivo === null) {
    responder(['success' => false, 'mensaje' => 'Usuario no encontrado']);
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

responder(['success' => true, 'mensaje' => 'Usuario eliminado correctamente']);
