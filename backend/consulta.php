<?php
/**
 * Lista de usuarios. Un superadmin ve todos; un admin/operador ve su departamento.
 */
require_once 'config.php';
require_once 'authz.php';

$conn = conectar();
$actorId = (int) ($_GET['id_usuario'] ?? 0);
$actor = $actorId > 0 ? usuarioActor($conn, $actorId) : null;

$where = '';
if ($actor !== null && !esSuperadmin($actor)) {
    $dep = (int) $actor['IdDepartamento'];
    if ($dep > 0) {
        $where = "WHERE u.IdDepartamento = $dep";
    } else {
        $where = "WHERE u.IdUsu = " . (int) $actor['IdUsu'];
    }
}

$sql = "SELECT u.IdUsu AS id, u.Nombre AS nombre, u.Apellidos AS apellidos, u.Usuario AS usuario,
               u.Correo AS correo, u.Estado AS estado, u.Dispositivo AS dispositivo,
               u.Rol AS rol, u.IdDepartamento AS id_departamento,
               d.Numero AS dep_numero, d.Torre AS dep_torre
        FROM Usuarios u
        LEFT JOIN Departamentos d ON d.IdDep = u.IdDepartamento
        $where
        ORDER BY u.Nombre ASC, u.Apellidos ASC";
$res = $conn->query($sql);

$usuarios = [];
while ($fila = $res->fetch_assoc()) {
    $fila['id'] = (int) $fila['id'];
    $fila['id_departamento'] = $fila['id_departamento'] !== null ? (int) $fila['id_departamento'] : null;
    $fila['departamento'] = $fila['id_departamento'] !== null
        ? ('Torre ' . $fila['dep_torre'] . ' · Depto ' . $fila['dep_numero'])
        : null;
    unset($fila['dep_numero'], $fila['dep_torre']);
    $usuarios[] = $fila;
}

responder(['success' => true, 'usuarios' => $usuarios]);
