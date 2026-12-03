# Textil Circular — App móvil

Aplicación Android (Kotlin + Jetpack Compose + Material 3) basada en la **Fundación Textil Circular**
([textilcircular.cl](https://textilcircular.cl)), que promueve la economía circular textil en Chile.

La app digitaliza dos líneas de trabajo de la fundación junto con gestión administrativa y sincronización remota con microservicios:

- **Directorio Textil Circular**: registro y búsqueda de emprendimientos de economía circular
  (segunda mano, arriendo, reparación, aprendizaje y suprarreciclaje) en las 16 regiones de Chile.
- **Donación Cuidada**: registro de donaciones de prendas con su estado. Lo que no es donable se deriva a reciclaje.
- **Panel de Administración**: vista exclusiva para cuentas administradoras (`admin@textilcircular.cl`) que permite consultar y filtrar usuarios registrados, emprendimientos y métricas globales de prendas donadas.

> Asignatura DSY1105 — Desarrollo de Aplicaciones Móviles · Evaluación Parcial 3

## Integrantes

| Nombre |
|---|
| Felipe Quiroga |
| Fernanda Peña |

Equipo N° _XX_ · Planificación en Trello: _enlace al tablero_

## Funcionalidades implementadas

| Requisito | Implementación |
|---|---|
| **Diseño visual Material 3** | Tema propio con la paleta de textilcircular.cl (cyan `#05C9CD`, amarillo `#FFDF01`, degradado `#111 → #1A3A3A → #0A2A2B`), fuentes de la web (Big Shoulders Display + Nunito), modo claro y oscuro |
| **Conexión a Backend REST** | Consumo de 3 microservicios independientes (`ms-usuarios`, `ms-emprendedoras`, `ms-donaciones`) mediante **Retrofit** + **OkHttp** + **Gson**, expuestos por túneles HTTPS o `adb reverse` |
| **Formularios validados** | Login, Registro de usuario, Registro/edición de emprendimiento y Donación cuidada. Cada campo tiene ícono, ✓/⚠ de estado, mensaje de error animado y texto de ayuda |
| **Validaciones desacopladas** | `domain/validation/Validadores.kt` (Kotlin puro, sin Android) + `CampoFormulario`. Los ViewModels validan y la UI solo muestra el estado. Incluye tests unitarios (`ValidadoresTest`) |
| **Navegación funcional** | Navigation Compose: Splash → Login/Registro → pestañas (Inicio, Directorio, Donar, Perfil) → Detalle / Formulario / Panel Admin, con barra inferior y back stack controlado |
| **Gestión de estado** | `StateFlow` + `UiState` inmutable por pantalla, `collectAsStateWithLifecycle`, eventos de una sola vez con `Channel` |
| **Almacenamiento híbrido** | Sincronización remota con **MySQL 8 (Docker)** + caché/persistencia local con **Room** (usuarios, emprendedoras, donaciones) y **DataStore** (sesión activa y último correo usado) |
| **Recursos nativos** | **Cámara** (`TakePicture` + `FileProvider` + permiso en tiempo de ejecución), **GPS** (`LocationManager` + `Geocoder` para autocompletar comuna/región), **Galería** (Photo Picker), **vibración háptica**, e intents a **teléfono, correo, mapas y compartir** |
| **Animaciones** | Splash animado, transiciones entre pantallas, contadores de impacto, entrada escalonada, "sacudida" del formulario con errores, íconos de validación, botón con estado de carga, corazón de favorito con rebote, pulso del GPS, barra de seguridad de contraseña, `animateItem` en listas |

## Arquitectura (MVVM + Microservicios)
