<?php
/** Lecturas de sensores. */
require_once 'config.php';

$conn = conectar();
$res = $conn->query(
    "SELECT IdSensor AS id, Temperatura AS temperatura, Humedad AS humedad, Fecha AS fecha
     FROM sensores ORDER BY IdSensor DESC LIMIT 50"
);

$sensores = [];
while ($fila = $res->fetch_assoc()) {
    $fila['id']          = (int) $fila['id'];
    $fila['temperatura'] = (float) $fila['temperatura'];
    $fila['humedad']     = (float) $fila['humedad'];
    $sensores[] = $fila;
}

responder(['success' => true, 'sensores' => $sensores]);
