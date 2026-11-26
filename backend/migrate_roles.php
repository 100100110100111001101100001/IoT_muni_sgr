<?php
/**
 * Migración y seed de roles/departamentos.
 * Ejecutar una vez en la instancia:  php /var/www/iot/migrate_roles.php
 *
 * - Tabla Departamentos
 * - Usuarios: Rol (superadmin|admin|operador) + IdDepartamento
 * - Índices únicos: un solo superadmin y un solo admin por departamento
 * - Usuarios demo: 1 superadmin, 1 admin por departamento y 2 operadores por departamento
 */
if (!isset($_SERVER['REQUEST_METHOD'])) $_SERVER['REQUEST_METHOD'] = 'CLI';
require_once __DIR__ . '/config.php';

$conn = conectar();

function colExiste(mysqli $conn, string $tabla, string $col): bool {
    $stmt = $conn->prepare(
        "SELECT 1 FROM information_schema.COLUMNS
         WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ? LIMIT 1"
    );
    $stmt->bind_param('ss', $tabla, $col);
    $stmt->execute();
    return $stmt->get_result()->num_rows > 0;
}

function idxExiste(mysqli $conn, string $tabla, string $idx): bool {
    $stmt = $conn->prepare(
        "SELECT 1 FROM information_schema.STATISTICS
         WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND INDEX_NAME = ? LIMIT 1"
    );
    $stmt->bind_param('ss', $tabla, $idx);
    $stmt->execute();
    return $stmt->get_result()->num_rows > 0;
}

function fkExiste(mysqli $conn, string $tabla, string $fk): bool {
    $stmt = $conn->prepare(
        "SELECT 1 FROM information_schema.TABLE_CONSTRAINTS
         WHERE CONSTRAINT_SCHEMA = DATABASE() AND TABLE_NAME = ?
           AND CONSTRAINT_NAME = ? AND CONSTRAINT_TYPE = 'FOREIGN KEY' LIMIT 1"
    );
    $stmt->bind_param('ss', $tabla, $fk);
    $stmt->execute();
    return $stmt->get_result()->num_rows > 0;
}

function paso(string $titulo, callable $fn): void {
    try {
        $fn();
        echo "[OK] $titulo\n";
    } catch (Throwable $e) {
        echo "[SKIP] $titulo -> " . $e->getMessage() . "\n";
    }
}

// 1) Departamentos
paso('Crear tabla Departamentos', function () use ($conn) {
    $conn->query(
        "CREATE TABLE IF NOT EXISTS Departamentos (
            IdDep INT AUTO_INCREMENT PRIMARY KEY,
            Numero VARCHAR(20) NOT NULL,
            Torre VARCHAR(20) NOT NULL,
            Descripcion VARCHAR(120) DEFAULT NULL,
            FechaCreacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
            UNIQUE KEY uk_departamento (Numero, Torre)
        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4"
    );
});

// 2) Columnas de rol y departamento
paso('Agregar columna Rol', function () use ($conn) {
    if (!colExiste($conn, 'Usuarios', 'Rol')) {
        $conn->query(
            "ALTER TABLE Usuarios
             ADD COLUMN Rol ENUM('superadmin','admin','operador') NOT NULL DEFAULT 'operador' AFTER Clave"
        );
    }
});

paso('Agregar columna IdDepartamento', function () use ($conn) {
    if (!colExiste($conn, 'Usuarios', 'IdDepartamento')) {
        $conn->query("ALTER TABLE Usuarios ADD COLUMN IdDepartamento INT NULL AFTER Rol");
    }
});

// 3) Columnas generadas para restricciones únicas
paso('Columna SuperadminUnico', function () use ($conn) {
    if (!colExiste($conn, 'Usuarios', 'SuperadminUnico')) {
        $conn->query(
            "ALTER TABLE Usuarios
             ADD COLUMN SuperadminUnico TINYINT AS (IF(Rol = 'superadmin', 1, NULL)) STORED"
        );
    }
});

paso('Columna AdminUnico', function () use ($conn) {
    if (!colExiste($conn, 'Usuarios', 'AdminUnico')) {
        $conn->query(
            "ALTER TABLE Usuarios
             ADD COLUMN AdminUnico VARCHAR(30) AS (IF(Rol = 'admin', CONCAT('D', IdDepartamento), NULL)) STORED"
        );
    }
});

paso('Índice único superadmin', function () use ($conn) {
    if (!idxExiste($conn, 'Usuarios', 'uk_superadmin')) {
        $conn->query("ALTER TABLE Usuarios ADD UNIQUE KEY uk_superadmin (SuperadminUnico)");
    }
});

paso('Índice único admin por departamento', function () use ($conn) {
    if (!idxExiste($conn, 'Usuarios', 'uk_admin_dep')) {
        $conn->query("ALTER TABLE Usuarios ADD UNIQUE KEY uk_admin_dep (AdminUnico)");
    }
});

paso('Índice IdDepartamento', function () use ($conn) {
    if (!idxExiste($conn, 'Usuarios', 'fk_usu_dep')) {
        $conn->query("ALTER TABLE Usuarios ADD KEY fk_usu_dep (IdDepartamento)");
    }
});

paso('Llave foránea Usuarios -> Departamentos', function () use ($conn) {
    if (!fkExiste($conn, 'Usuarios', 'fk_usu_dep')) {
        $conn->query(
            "ALTER TABLE Usuarios
             ADD CONSTRAINT fk_usu_dep FOREIGN KEY (IdDepartamento)
             REFERENCES Departamentos(IdDep) ON DELETE SET NULL"
        );
    }
});

// 4) Departamentos demo
$departamentos = [
    ['101', 'A', 'Condominio SGR · Torre A'],
    ['204', 'B', 'Condominio SGR · Torre B'],
];
$stmtDep = $conn->prepare(
    "INSERT INTO Departamentos (Numero, Torre, Descripcion) VALUES (?, ?, ?)
     ON DUPLICATE KEY UPDATE Descripcion = VALUES(Descripcion)"
);
foreach ($departamentos as $dep) {
    $stmtDep->bind_param('sss', $dep[0], $dep[1], $dep[2]);
    $stmtDep->execute();
}

function idDepartamento(mysqli $conn, string $numero, string $torre): int {
    $stmt = $conn->prepare("SELECT IdDep FROM Departamentos WHERE Numero = ? AND Torre = ? LIMIT 1");
    $stmt->bind_param('ss', $numero, $torre);
    $stmt->execute();
    $fila = $stmt->get_result()->fetch_assoc();
    return (int) $fila['IdDep'];
}

$depA = idDepartamento($conn, '101', 'A');
$depB = idDepartamento($conn, '204', 'B');

// 5) Usuarios demo
$usuarios = [
    // nombre, apellidos, correo, clave, rol, departamento
    ['Super', 'Admin', 'superadmin@penkapp.cl', 'Super2026!', 'superadmin', null],
    ['Admin', 'Torre A 101', 'admin101@penkapp.cl', 'Admin2026!', 'admin', $depA],
    ['Operador', 'A1', 'op101a@penkapp.cl', 'Operador2026!', 'operador', $depA],
    ['Operador', 'A2', 'op101b@penkapp.cl', 'Operador2026!', 'operador', $depA],
    ['Admin', 'Torre B 204', 'admin204@penkapp.cl', 'Admin2026!', 'admin', $depB],
    ['Operador', 'B1', 'op204a@penkapp.cl', 'Operador2026!', 'operador', $depB],
    ['Operador', 'B2', 'op204b@penkapp.cl', 'Operador2026!', 'operador', $depB],
];

$buscar = $conn->prepare("SELECT IdUsu FROM Usuarios WHERE Correo = ? OR Usuario = ? LIMIT 1");
$insertar = $conn->prepare(
    "INSERT INTO Usuarios (Nombre, Apellidos, Usuario, Correo, Clave, Rol, IdDepartamento, Estado)
     VALUES (?, ?, ?, ?, ?, ?, ?, 'activo')"
);
$actualizar = $conn->prepare(
    "UPDATE Usuarios SET Nombre = ?, Apellidos = ?, Rol = ?, IdDepartamento = ?, Clave = ?, Estado = 'activo'
     WHERE IdUsu = ?"
);

foreach ($usuarios as $u) {
    [$nombre, $apellidos, $correo, $clave, $rol, $idDep] = $u;
    $hash = password_hash($clave, PASSWORD_DEFAULT);

    $buscar->bind_param('ss', $correo, $correo);
    $buscar->execute();
    $res = $buscar->get_result();

    try {
        if ($res->num_rows > 0) {
            $id = (int) $res->fetch_assoc()['IdUsu'];
            $actualizar->bind_param('sssisi', $nombre, $apellidos, $rol, $idDep, $hash, $id);
            $actualizar->execute();
            echo "[USER] actualizado $correo ($rol)\n";
        } else {
            $insertar->bind_param('ssssssi', $nombre, $apellidos, $correo, $correo, $hash, $rol, $idDep);
            $insertar->execute();
            echo "[USER] creado $correo ($rol)\n";
        }
    } catch (Throwable $e) {
        echo "[USER] error con $correo -> " . $e->getMessage() . "\n";
    }
}

// El usuario demo temporal creado antes ya no es necesario.
paso('Eliminar usuario demo temporal', function () use ($conn) {
    $conn->query("DELETE FROM Usuarios WHERE Correo = 'demo@penkapp.cl'");
});

echo "\n=== RESUMEN ===\n";
$res = $conn->query(
    "SELECT u.IdUsu, u.Correo, u.Rol, u.IdDepartamento, d.Numero, d.Torre
     FROM Usuarios u LEFT JOIN Departamentos d ON d.IdDep = u.IdDepartamento
     ORDER BY u.Rol ASC, u.IdDepartamento ASC, u.IdUsu ASC"
);
while ($f = $res->fetch_assoc()) {
    $dep = $f['IdDepartamento'] ? ("Torre {$f['Torre']} · Depto {$f['Numero']}") : "—";
    echo "{$f['IdUsu']}  {$f['Correo']}  {$f['Rol']}  {$dep}\n";
}
