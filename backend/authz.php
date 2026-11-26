<?php
/**
 * Helpers de autorización por rol y departamento.
 * Roles: superadmin (único), admin (uno por departamento), operador (solo observación).
 */
require_once __DIR__ . '/config.php';

function usuarioActor(mysqli $conn, int $id): ?array {
    if ($id <= 0) return null;
    $stmt = $conn->prepare(
        "SELECT IdUsu, Nombre, Apellidos, Rol, IdDepartamento, Estado
         FROM Usuarios WHERE IdUsu = ? LIMIT 1"
    );
    $stmt->bind_param('i', $id);
    $stmt->execute();
    $res = $stmt->get_result();
    return $res->num_rows > 0 ? $res->fetch_assoc() : null;
}

function esSuperadmin(array $usuario): bool {
    return $usuario['Rol'] === 'superadmin';
}

function esAdmin(array $usuario): bool {
    return $usuario['Rol'] === 'admin';
}

function esOperador(array $usuario): bool {
    return $usuario['Rol'] === 'operador';
}

function negar(string $mensaje): void {
    responder(['success' => false, 'mensaje' => $mensaje, 'codigo' => 'NO_AUTORIZADO']);
}

/** Exige un actor con rol superadmin o admin y cuenta activa. */
function exigirGestor(?array $actor): array {
    if ($actor === null) {
        negar('Debes iniciar sesión como administrador');
    }
    if ($actor['Estado'] !== 'activo') {
        negar('La cuenta está inactiva o bloqueada');
    }
    if (!esSuperadmin($actor) && !esAdmin($actor)) {
        negar('Permisos insuficientes: se requiere un administrador');
    }
    return $actor;
}

/** Devuelve true si el actor puede operar sobre el usuario objetivo. */
function puedeGestionarUsuario(array $actor, array $objetivo): bool {
    if (esSuperadmin($actor)) {
        return true;
    }
    if (esAdmin($actor)) {
        return $objetivo['Rol'] === 'operador'
            && (int) $objetivo['IdDepartamento'] === (int) $actor['IdDepartamento'];
    }
    return false;
}

function departamentoExiste(mysqli $conn, int $idDep): bool {
    if ($idDep <= 0) return false;
    $stmt = $conn->prepare("SELECT IdDep FROM Departamentos WHERE IdDep = ? LIMIT 1");
    $stmt->bind_param('i', $idDep);
    $stmt->execute();
    return $stmt->get_result()->num_rows > 0;
}

function existeAdminEnDepartamento(mysqli $conn, int $idDep, int $excluirId = 0): bool {
    $stmt = $conn->prepare(
        "SELECT COUNT(*) AS n FROM Usuarios
         WHERE Rol = 'admin' AND IdDepartamento = ? AND IdUsu <> ?"
    );
    $stmt->bind_param('ii', $idDep, $excluirId);
    $stmt->execute();
    $fila = $stmt->get_result()->fetch_assoc();
    return ((int) $fila['n']) > 0;
}
