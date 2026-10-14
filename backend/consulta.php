<?php
/** Lista todos los usuarios. */
require_once 'config.php';

$conn = conectar();
$res = $conn->query(
    "SELECT IdUsu AS id, Nombre AS nombre, Apellidos AS apellidos, Usuario AS usuario,
            Correo AS correo, Estado AS estado, Dispositivo AS dispositivo
     FROM Usuarios ORDER BY Nombre ASC, Apellidos ASC"
);

$usuarios = [];
while ($fila = $res->fetch_assoc()) {
    $fila['id'] = (int) $fila['id'];
    $usuarios[] = $fila;
}

responder(['success' => true, 'usuarios' => $usuarios]);
