<?php
/**
 * Configuración de conexión a MySQL + helpers JSON.
 * Credenciales por variables de entorno con valores por defecto para desarrollo.
 */

define('DB_HOST', getenv('DB_HOST') ?: 'localhost');
define('DB_USER', getenv('DB_USER') ?: 'pnk_iot_user');
define('DB_PASSWORD', getenv('DB_PASSWORD') ?: 'PnklotIot_2026!');
define('DB_NAME', getenv('DB_NAME') ?: 'pnkcl_iot');

header('Content-Type: application/json; charset=utf-8');
header('Access-Control-Allow-Origin: *');
header('Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS');
header('Access-Control-Allow-Headers: Content-Type');

if ($_SERVER['REQUEST_METHOD'] === 'OPTIONS') {
    http_response_code(204);
    exit;
}

function conectar(): mysqli {
    mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);
    $conn = new mysqli(DB_HOST, DB_USER, DB_PASSWORD, DB_NAME);
    $conn->set_charset('utf8mb4');
    return $conn;
}

/**
 * Siempre responde HTTP 200 con el resultado en JSON (`success` indica el estado).
 * Esto simplifica el consumo desde Volley en la app Android.
 */
function responder(array $data, int $code = 200): void {
    http_response_code(200);
    echo json_encode($data, JSON_UNESCAPED_UNICODE);
    exit;
}

function leerJson(): array {
    $raw = file_get_contents('php://input');
    $data = json_decode($raw, true);
    return is_array($data) ? $data : [];
}
