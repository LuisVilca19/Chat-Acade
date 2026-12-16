# Trazo — Caché local, sincronización y rendimiento

**Fecha:** 15 de diciembre de 2026  
**Rama:** `codex/trazo-enfoque` (`main` se mantiene intacta en `84b1b09`)  
**Alcance:** arquitectura Local First para la app Android (`app/`). El servidor de IA (`server/`) no se modificó.

---

## 1. Qué cambia para el estudiante

- Al abrir Trazo, Aula Virtual muestra primero la información académica guardada (cursos, próximas entregas, calendario, semanas, actividades y detalle de tareas) y actualiza en segundo plano.
- Primera visita a una tarea: se muestra la cabecera conocida y esqueletos nativos de Compose mientras llega el detalle.
- Visitas posteriores: los datos guardados aparecen de inmediato; instrucciones y recursos se actualizan de forma independiente con una transición suave.
- Sin Internet se puede consultar lo ya sincronizado, con el aviso `Sin conexión · Agenda actualizada hace N min`. Las acciones que requieren red (entrega, cierre, quitar archivo, subir a Mis Recursos, generar/analizar con IA, abrir recursos) quedan deshabilitadas.
- Al recuperar la conexión se dispara una actualización y el aviso desaparece cuando termina correctamente.
- Deslizar hacia abajo en Inicio, Cursos, Tareas, Calendario, Espacios y Mis recursos fuerza una actualización manual.

---

## 2. Almacenamiento local

- **Motor:** Room/SQLite existente (`trazo.db`), ahora en **versión 2**.
- **Migración 1 → 2** (`AcademicDao.kt`, `academicMigration`): crea la tabla `academic_cache` sin tocar las tablas del Asistente (`workspaces`, `workspace_sections`, `workspace_sources`, `messages`, `plan_steps`, `ai_questions`).
- **Tabla `academic_cache`:** clave primaria compuesta `(owner, slot)` con `payload` JSON, `saved` y `expires` (epoch ms).
- **Separación por cuenta y periodo:** `owner = "$persId/$period"` (por ejemplo `10427/20262`). Cambiar de cuenta o de periodo usa un espacio distinto; los datos de otro espacio no se leen ni se mezclan.
- **Asistente independiente:** sus hilos, ficha, mensajes, plan y ruta del PDF siguen en sus propias tablas. La caché académica no los altera ni los borra.
- **Metadatos de recursos:** se guardan nombre, tipo, tamaño y `address`. Los PDF no se descargan automáticamente; se abren solo cuando el estudiante lo pide.

### Claves (`slot`) y vencimientos (`TTL`)

| Dato | Slot | Vencimiento |
|---|---|---|
| Cursos | `courses` | 6 h (`COURSE_TTL`) |
| Detalle de curso | `course/{courseId}` | 6 h |
| Semanas y semana actual | `weeks/{courseId}` | 6 h |
| Mes del calendario | `month/{YYYY-MM}` | 15 min (`FEED_TTL`) |
| Actividades de una semana | `activities/{courseId}/{weekId}` | 15 min |
| Agenda local del Dashboard | `agenda/{YYYY-MM}` | 15 min |
| Cabecera/detalle de actividad | `detail/{courseId}/{activityId}` | 30 min (`DETAIL_TTL`) |
| Recursos adicionales de actividad | `resources/{courseId}/{activityId}` | 30 min |
| Identificador real resuelto desde calendario | `id/{courseId}\|{título}\|{fecha}` | Permanente durante el periodo (`Long.MAX_VALUE`) |

> Los TTL indican **cuándo se vuelve a consultar SIGEUN al usar el dato**. No hay un trabajo periódico en segundo plano (WorkManager) con la app cerrada; la sincronización ocurre al abrir/volver a una pantalla, en el tick de 60 s mientras la app está visible y en línea, al deslizar hacia abajo y al recuperar la conexión.

---

## 3. Capa de datos

### `AcademicCache` (`data/AcademicCache.kt`)

- `load(slot, ttl, fetch)`: devuelve el valor local vigente si no venció; si venció y hay red, consulta SIGEUN y guarda; si falla la red, **conserva el valor anterior** y registra el slot en `failures`. Si no hay conexión, lanza el error solo cuando no existe copia local.
- `invalidate()`: en una actualización manual incrementa `generation` y marca `expires = 0` en todos los slots del owner **excepto** `id/%` (los identificadores reales de tareas se reutilizan durante el periodo). Las escrituras de solicitudes antiguas cuya `epoch` ya no coincide se descartan con `CancellationException`, evitando que una sincronización vieja sobrescriba datos recientes.
- `SharedReads`: deduplica solicitudes simultáneas idénticas a la misma clave; las comparten y se cancelan al quedar sin usuarios.
- `RequestGate`: cola compartida por `SigeunApi` que conserva la separación de **350 ms** entre solicitudes y atiende por prioridad:
  - **Alta (`RequestLevel.user`)** — solicitudes iniciadas por el usuario (por ejemplo, abrir una tarea).
  - **Media (`RequestLevel.visible`)** — actualización de la pantalla visible / mes actual.
  - **Baja (`RequestLevel.background`)** — meses adicionales, semanas y actividades de fondo.
- `codec`: JSON tolerante (`ignoreUnknownKeys`) con serializadores para `LocalDate` y `LocalDateTime` (`DateCodec`, `DateTimeCodec` en `data/model/AcademicDates.kt`).

### Repositorio SIGEUN (`SigeunAulaRepository.kt`)

- `getCourses`, `getCourse`, `getWeeks`, `getCurrentWeek`, `getActivities`, `getCalendarEvents` (por mes), `getHeader`, `additionalResources` y la resolución de IDs usan la caché cuando hay owner.
- Se eliminaron las cachés en memoria que se invalidaban solas (`coursesCache` parcial, `allActivitiesCache`, `calendarEventsCache`, `themesCache`, `weeksCache`); se conservan las cachés ligeras de la sesión para participantes, notas, archivos de Mis Recursos y el mapa de actividades ya cargadas.
- El calendario prioriza el mes actual (prioridad visible) y carga los meses restantes en segundo plano; si un mes falla, se conserva lo que ya estaba.
- Los estados de entrega ya no se escriben en `TokenStore` como fuente de verdad; se manejan en memoria con confirmación explícita (ver sección 5).

### `DashboardStore` (`data/DashboardStore.kt`)

- Estado ampliado: `updated` (marca de tiempo de la agenda guardada), `manual` (actualización por gesto), `stale` (datos incompletos o sin conexión).
- `refresh(force)`:
  1. Lee de Room la agenda y los cursos guardados y los emite **antes** de esperar la red (solo si `loading` y no hay cursos aún evita mostrar el esqueleto de pantalla completa).
  2. Si no hay conexión, se queda con la copia local y marca `stale = true`.
  3. Si hay conexión, consulta cursos, calendario y actividades recientes; la agenda solo se guarda si no hubo fallos en cursos/meses/semanas/actividades (`incomplete == false`).
  4. Al finalizar, actualiza `updated`, `stale` y `courses` en un solo estado.
- Throttle: sin `force` no repite la actualización si ya hay un job activo o si pasaron menos de 15 min (`FEED_TTL`).
- `syncAllStatuses()` corre en prioridad de fondo y solo marca la sincronización completa si no hubo fallos.

### Conectividad (`RepositoryProvider.kt`)

- `online: StateFlow<Boolean>` se deriva de `ConnectivityManager`: red por defecto con `NET_CAPABILITY_VALIDATED`.
- Al iniciar se evalúa el estado actual (permite arrancar sin Internet y mostrarlo de inmediato).
- Callbacks: `onAvailable`, `onCapabilitiesChanged` y `onLost`. Al pasar de sin conexión a conectado se ejecuta `dashboard.refresh(force = true)` una sola vez.
- Permiso añadido al manifiesto: `ACCESS_NETWORK_STATE`.

---

## 4. Interfaz y carga progresiva

- `LocalContent.kt` envuelve Inicio, Espacios, Cursos, Tareas, Calendario y Asistente: muestra el aviso superior (`Sin conexión` o `Sincronización incompleta` con antigüedad) y habilita `PullToRefreshBox` cuando corresponde.
- `ActivityScreen.kt`:
  - **Primera visita sin copia local:** cabecera con título y fecha conocidos, indicador de progreso y esqueletos de `Tu trabajo`, `Instrucciones` y `Recursos`.
  - **Visita con copia local:** pinta de inmediato el detalle guardado; luego actualiza la cabecera y, por separado, los recursos (`resourcesPending` + `animateContentSize`), con aviso `Recursos sin actualizar` y botón `Reintentar` si fallan.
  - Si está sin conexión o mostrando copia guardada: aviso `Sin conexión · Copia guardada` / `Mostrando la copia guardada`.
- `CourseScreen.kt`: muestra curso y semanas guardados antes de la red.
- Navegación (`AppNavigation.kt`): `launchSingleTop` y guardas para evitar destinos duplicados al pulsar dos veces; `LocalContent` en cada destino del Aula.
- Asistente: conserva sus indicadores de progreso Lottie; el envío, desarrollo del informe y confirmaciones de entrega se deshabilitan sin conexión.

---

## 5. Integridad de las entregas

- **Estados verificados no se pisan con copias antiguas:**
  - `DashboardStore.verified` conserva el estado confirmado por el usuario/SIGEUN y se aplica sobre eventos y actividades aunque llegue una sincronización antigua.
  - `SigeunAulaRepository.confirmed` hace lo mismo en actividades y calendario.
  - `applyTaskAttachments` en `ActivityScreen` solo marca `COMPLETO` si la verificación real de `getTaskAttachments` muestra archivos o cierre; si el detalle guardado decía `COMPLETO` pero SIGEUN no confirma archivos, lo revierte a `NO_ENTREGADO`.
- **Verificación antes de operar:** los botones de adjuntar, marcar terminada y quitar archivo permanecen deshabilitados mientras no haya verificación fresca de `taskAttachments` (`submitting || !online || attachmentsLoading || attachmentsError != null || taskAttachments == null`).
- **Antes de entregar/cerrar:** `respondActivity` y `updateTaskClosure` llaman a `verifyOpen(activityId)`, que exige conexión, sesión activa de la caché y que la tarea no esté cerrada. `uploadRepositoryFile`, `getTaskAttachments`, `deleteTaskFile` y `cacheActivityStatus` también validan sesión/conexión y pertenencia a la sesión anterior (`cache.checkSession()`).
- **Mis Recursos:** no se añadió ningún borrado de archivos existentes; los dos PDFs huérfanos de la prueba anterior permanecen intactos. En las pruebas de esta ronda **no se ejecutó ninguna entrega real ni cierre de tarea**.
- **Sesión anterior:** al cambiar de cuenta/periodo, `renewRepository()` marca la caché anterior como inactiva (`active = false`), de modo que las corrutinas viejas no escriben ni operan sobre la nueva cuenta.

---

## 6. Instrumentación de tiempos (solo debug)

- `LoadTrace.kt` registra con `Log.d("TrazoLatency", "<etapa> <ms>")` únicamente si la app es `debuggable`; no incluye credenciales ni contenido académico.
- Etapas: `tap` (toque → primer frame del destino), `detail` (carga del detalle guardado), `courses` (Aula con cursos), `month` (cambio de mes), `back` (retorno a Inicio).
- En este teléfono el nivel global de tags de log es `I`; para ver los `Log.d` de depuración se puede habilitar temporalmente:
  `adb shell setprop log.tag.TrazoLatency D` y leer con `adb logcat -d -s TrazoLatency:D`.

---

## 7. Pruebas automatizadas

Comando (el entorno de esta PC no tiene `JAVA_HOME` global; usar el JBR de Android Studio):

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat testDebugUnitTest assembleDebug --console=plain
```

Resultado: **BUILD SUCCESSFUL**; **11 pruebas, 0 fallos**:

- `AcademicCacheTest` (5):
  - `offlineRestartAndScope`: lectura sin conexión tras reinicio simulado y aislamiento por cuenta/periodo.
  - `concurrentRefreshAndReuse`: 10 solicitudes simultáneas comparten una sola descarga.
  - `failurePreservesOldValueAndManualRefreshKeepsIds`: un fallo conserva el valor anterior, la actualización manual invalida TTL pero conserva `id/%`.
  - `oldRequestCannotOverwriteRefresh`: una solicitud lenta de antes de invalidar no sobrescribe la nueva.
  - `priorityBetweenWaitingRequests`: la cola atiende usuario → visible → fondo.
- `FocusPlanTest` (2), `CalendarStatusTest` (3), `ExampleUnitTest` (1) siguen pasando.

---

## 8. Validación en el teléfono físico

**Dispositivo:** Xiaomi `2412DPC0AG` (Android 17, 1220×2712, ADB `4TAIO7OZEEJNQCHY`), build `debug` instalado con `adb install -r` (sin borrar datos).

### Migración y conservación

- `trazo.db` quedó en `user_version = 2` con la tabla `academic_cache` creada.
- Se conservaron los **8 hilos** y **63 mensajes** del Asistente, la sesión de SIGEUN y la configuración; no se perdió información.
- La primera apertura tras instalar mostró Aula y el Asistente con normalidad.

### Tiempos medidos (instrumentación `TrazoLatency`, esta ronda)

| Operación | Medición | Objetivo del plan |
|---|---:|---:|
| Respuesta visual al toque (tarjeta de tarea → pantalla destino) | 71–88 ms | < 100 ms |
| Apertura de tarea almacenada (proceso caliente, primera y segunda) | 169–232 ms | < 300 ms |
| Apertura de tarea almacenada (proceso recién iniciado) | 204 ms | < 300 ms |
| Visualización de cursos almacenados (Aula) | 275–332 ms | < 300 ms (cerca del límite) |
| Cambio de mes del calendario | 89–109 ms | < 100 ms (cerca del límite) |
| Regreso a pantalla anterior (botón Volver) | 214–228 ms | < 200 ms (cerca del límite) |
| Inicio en frío del proceso (`am start -W TotalTime`) | 1165–1184 ms | — |

Nota: la medición previa del otro agente en la misma rama reportó la segunda apertura de Proyecto Final bajando de **1204 ms a 187 ms**, y la primera en **958 ms**; en esta ronda, con la app ya instalada y la caché poblada, la primera apertura en proceso nuevo midió **204 ms**. Las cifras varían según el estado de JIT/caché del dispositivo.

### Escenarios probados

- [x] Primera apertura en frío del proceso y segunda apertura con caché.
- [x] Reinicio completo de la app (force-stop + inicio) con y sin conexión.
- [x] Rotación a horizontal y regreso a vertical en detalle de tarea (sin crash, contenido conservado).
- [x] Pulsaciones repetidas sobre la misma tarea (un solo retroceso vuelve a Inicio, sin ventanas duplicadas).
- [x] Navegación durante una sincronización (pull-to-refresh y apertura inmediata de Calendario; aviso `Verificando entregas con SIGEUN.`, sin crash).
- [x] Modo avión: aviso `Sin conexión · Copia guardada`, `Sin conexión. Entrega sin verificar.`, botones de entrega deshabilitados y acceso a recursos deshabilitado.
- [x] Reinicio de la app en modo avión: hilos del Asistente y cursos guardados visibles con `Sin conexión · Agenda actualizada hace 3 min`.
- [x] Regreso a conexión: actualización automática forzada, agenda y cursos regrabados en Room y aviso retirado al terminar.
- [x] Cambio de mes del calendario con datos almacenados.
- [x] Migración de base de datos v1→v2 sin pérdida de hilos, mensajes ni configuración.
- [x] Sin entregas reales ni cierres en SIGEUN; PDFs existentes de Mis Recursos intactos.

### No validado manualmente en esta ronda

- Conexión lenta simulada (solo se probó sin conexión y conexión normal).
- Cambio de cuenta/periodo en el teléfono (el aislamiento por `owner` está cubierto por `offlineRestartAndScope`).
- Comportamiento con la app cerrada durante horas (los TTL se aplican al volver a abrir; no hay sincronización periódica en segundo plano).

---

## 9. Archivos principales

**Nuevos**

- `app/src/main/java/com/example/aulavirtualr/data/AcademicCache.kt`
- `app/src/main/java/com/example/aulavirtualr/data/LoadTrace.kt`
- `app/src/main/java/com/example/aulavirtualr/data/local/db/AcademicDao.kt`
- `app/src/main/java/com/example/aulavirtualr/data/model/AcademicDates.kt`
- `app/src/main/java/com/example/aulavirtualr/ui/components/LocalContent.kt`
- `app/src/test/java/com/example/aulavirtualr/data/AcademicCacheTest.kt`

**Modificados**

- `AndroidManifest.xml` (`ACCESS_NETWORK_STATE`)
- `data/DashboardStore.kt`
- `data/RepositoryProvider.kt`
- `data/local/db/TrazoDatabase.kt` (versión 2 + migración)
- `data/model/Models.kt` (`@Serializable` + serializadores de fechas)
- `data/remote/sigeun/SigeunApi.kt` (cola de prioridad `RequestGate`)
- `data/repository/SigeunAulaRepository.kt` (caché persistente, verificación, sesión)
- `ui/navigation/AppNavigation.kt`, `ui/screens/activity/ActivityScreen.kt`, `ui/screens/calendar/CalendarScreen.kt`, `ui/screens/course/CourseScreen.kt`, `ui/screens/home/HomeScreen.kt`, `ui/screens/resources/ResourcesScreen.kt`, `ui/screens/assistant/AssistantChat.kt`, `ui/screens/assistant/AssistantScreen.kt`

---

## 10. Nota para el informe y la exposición

Este bloque alimenta los criterios de **arquitectura**, **persistencia**, **experiencia de usuario** y **robustez** de la guía: Room con migración, patrón local-first, deduplicación y priorización de red, carga progresiva con Compose, modo sin conexión y verificación antes de acciones críticas. Mantener el encuadre: Trazo sigue siendo un espacio de **planificación y borrador**; el PDF es un documento de trabajo y la entrega formal en SIGEUN requiere confirmación explícita del estudiante.
