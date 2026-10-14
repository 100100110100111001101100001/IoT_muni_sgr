-- PNK SGR IoT — Esquema (la base ya fue creada con bootstrap.sql)
USE pnkcl_iot;

CREATE TABLE IF NOT EXISTS Usuarios (
    IdUsu        INT AUTO_INCREMENT PRIMARY KEY,
    Nombre       VARCHAR(100) NOT NULL,
    Apellidos    VARCHAR(100) NOT NULL,
    Usuario      VARCHAR(120) NOT NULL UNIQUE,
    Correo       VARCHAR(120) NOT NULL UNIQUE,
    Clave        VARCHAR(255) NOT NULL,
    Estado       ENUM('activo','bloqueado') NOT NULL DEFAULT 'activo',
    Dispositivo  VARCHAR(100) DEFAULT NULL,
    FechaCreacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS recuperacion (
    IdRec  INT AUTO_INCREMENT PRIMARY KEY,
    IdUsu  INT NOT NULL,
    Codigo VARCHAR(6) NOT NULL,
    Expira DATETIME NOT NULL,
    Usado  TINYINT(1) NOT NULL DEFAULT 0,
    CONSTRAINT fk_recuperacion_usuario FOREIGN KEY (IdUsu) REFERENCES Usuarios(IdUsu) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS sensores (
    IdSensor    INT AUTO_INCREMENT PRIMARY KEY,
    Temperatura DECIMAL(5,2) NOT NULL,
    Humedad     DECIMAL(5,2) NOT NULL,
    Fecha       TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sincronizacion (
    IdSinc      INT AUTO_INCREMENT PRIMARY KEY,
    UuidCliente VARCHAR(36) NOT NULL UNIQUE,
    Tabla       VARCHAR(50) NOT NULL,
    IdRegistro  INT DEFAULT NULL,
    Accion      ENUM('insert','update','delete') NOT NULL,
    Estado      ENUM('pendiente','confirmado') NOT NULL DEFAULT 'confirmado',
    Fecha       TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO sensores (Temperatura, Humedad) VALUES
    (21.50, 48.00),
    (22.10, 47.30),
    (20.80, 50.10),
    (23.40, 45.70),
    (24.00, 44.20);
