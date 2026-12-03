# Textil Circular — Backend (Microservicios)

Arquitectura de microservicios RESTful desarrollada en **Java + Spring Boot** y orquestada con **Docker Compose**, diseñada para proveer persistencia centralizada y lógica de negocio a la aplicación móvil **Textil Circular**.

> Asignatura DSY1105 — Desarrollo de Aplicaciones Móviles · Evaluación Parcial 3

## Integrantes

| Nombre |
|---|
| Felipe Quiroga |
| Fernanda Peña |

---

## Arquitectura del Sistema

El backend sigue un patrón de **base de datos por microservicio** (*Database-per-Service*), aislando cada dominio funcional en su propio contenedor y esquema de **MySQL 8.0**:

| Microservicio | Descripción | Base de Datos | Puerto Local (v1 / v2) |
|---|---|---|---|
| **`ms-usuarios`** | Registro, autenticación, validación y listado de usuarios (incluye consulta administrativa) | `textil_usuarios` | `8081` / `9081` |
| **`ms-emprendedoras`** | Gestión CRUD del directorio de emprendimientos textiles circulares | `textil_emprendedoras` | `8082` / `9082` |
| **`ms-donaciones`** | Registro, seguimiento y conteo total de prendas donadas | `textil_donaciones` | `8083` / `9083` |
| **MySQL 8.0** | Motor de persistencia relacional compartido por esquemas independientes | — | `3307` / `3308` |

---

## Estructura del Proyecto

```text
backend/
├── docker-compose.yml          # Orquestación de contenedores (MySQL + 3 microservicios)
├── ms-usuarios/                # API REST de gestión de usuarios y autenticación
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/main/java/...
├── ms-emprendedoras/           # API REST del directorio de emprendimientos
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/main/java/...
└── ms-donaciones/              # API REST de registro de donaciones cuidadas
    ├── Dockerfile
    ├── pom.xml
    └── src/main/java/...
