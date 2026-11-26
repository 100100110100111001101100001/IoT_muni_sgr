<?php
/** Lista de departamentos (para formularios de administración). */
require_once 'config.php';

$conn = conectar();
$res = $conn->query(
    "SELECT IdDep AS id, Numero AS numero, Torre AS torre, Descripcion AS descripcion
     FROM Departamentos ORDER BY Torre ASC, Numero ASC"
);

$departamentos = [];
while ($fila = $res->fetch_assoc()) {
    $fila['id'] = (int) $fila['id'];
    $departamentos[] = $fila;
}

responder(['success' => true, 'departamentos' => $departamentos]);
