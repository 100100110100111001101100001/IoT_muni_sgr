<?php
/** Eliminación de usuario. */
require_once 'config.php';

$id = 0;
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $body = leerJson();
    $id = (int) ($body['id'] ?? ($_POST['id'] ?? 0));
} else {
    $id = (int) ($_GET['id'] ?? 0);
}

if ($id <= 0) {
    responder(['success' => false, 'mensaje' => 'Identificador inválido']);
}

$conn = conectar();
$stmt = $conn->prepare("DELETE FROM Usuarios WHERE IdUsu = ?");
$stmt->bind_param('i', $id);
$stmt->execute();

responder(['success' => true, 'mensaje' => 'Usuario eliminado correctamente']);
