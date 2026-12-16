# Handoff — Trazo / Chat-Acade

**Fecha:** 14 de diciembre de 2026  
**Estado:** app con chat + IA + PDF funcionando. Rediseño del chat y persistencia SQLite pendientes.  
**Entrega:** jueves 17 (subida) y viernes 18 (exposición), confirmado por el estudiante.  
**Ojo:** el PDF de la guía decía 15/12; SIGEUN mostraba 17/12. Confirmar con el docente.

---

## Actualización — 15 de diciembre de 2026, 23:10

**Rama:** `trazo-enfoque` · `main` en `f2fc1ec` (solo README público) · trabajo Local First commiteado y publicado en `trazo-enfoque`.

- **Optimización Local First** (fases 1–5 del `PLAN.md`): Room v1→v2 con `academic_cache` y migración, TTL por tipo de dato, separación por cuenta/periodo, deduplicación de solicitudes (`SharedReads`), cola con prioridades y 350 ms (`RequestGate`), invalidación por generación, esqueletos de carga progresiva en la primera visita a tarea, refresco independiente de recursos, modo sin conexión con aviso de antigüedad, pull-to-refresh y verificación de entregas antes de operar.
- **Correcciones de esta ronda:** error de compilación en `ActivityScreen.confirmRemove` (variable `verified` duplicada, renombrada a `snapshot`) y detección de conectividad en `RepositoryProvider` (callbacks `onAvailable`/`onCapabilitiesChanged`/`onLost` + estado inicial, porque el modo avión no actualizaba el aviso offline).
- **Pruebas:** `testDebugUnitTest assembleDebug` OK (11 pruebas, 0 fallos, incluidas 5 de `AcademicCacheTest`).
- **Teléfono físico:** APK `debug` instalado con `adb install -r` (sin borrar datos). Migración v2 aplicada conservando 8 hilos y 63 mensajes; probados reinicio en frío, rotación, doble toque, navegación durante sincronización, modo avión, reinicio offline, reconexión y cambio de mes. Sin entregas reales ni cierres; PDFs de Mis Recursos intactos.
- **Mediciones (esta ronda):** toque 71–88 ms; detalle de tarea 169–232 ms (204 ms en proceso nuevo); cursos 275–332 ms; cambio de mes 89–109 ms; volver 214–228 ms.
- **Detalle completo, TTLs, riesgos y pendientes:** `docs/CACHE_Y_SINCRONIZACION.md`.

**Pendiente inmediato para el 17/18:** 3 pruebas de usuario, informe de 15 secciones, PPT, APK/ZIP final y decidir nombre/`compileSdk 36`. No tocar la entrega real de SIGEUN ni los PDFs huérfanos.

> Nota: las secciones siguientes de este handoff son históricas (13–14 dic) y pueden estar desactualizadas respecto a la rama actual.

---

## Actualización — 13 de diciembre de 2026, 22:15

**Commit:** `aade243` · `main == origin/main` · working tree limpio.

Implementado desde el handoff original:

- **Room/SQLite real** (`trazo.db`): `workspaces`, `workspace_sections`, `workspace_sources`, `messages`, `plan_steps`, `ai_questions`. Los hilos, la ficha, los mensajes, las preguntas, el plan y la ruta del PDF sobreviven al cierre de la app.
- **ViewModel del asistente**: estado del flujo, llamadas de IA, persistencia y cancelación.
- **Rediseño del chat**: estado vacío centrado, cabecera compacta del proyecto, “Ver consigna” desplegable, composer con `+`, preguntas una a una, plan real con progreso y tarjeta del documento.
- **Detener** con cancelación real de la llamada OkHttp (`AiApi.cancel()`), sin dejar mensajes de error falsos.
- **Deshacer** del último mensaje escrito por el estudiante: lo quita del chat junto con sus respuestas, descarta plan/preguntas y devuelve el texto al composer.
- **Plan**: termina en “Revisar el documento” y el cierre es local (“Planificación lista”). Las acciones de SIGEUN quedan dentro de “Entrega”, colapsadas y con advertencia explícita. **Adjuntar y marcar terminada siguen sin probarse.**
- **Iconos del composer centrados** respecto al campo de texto.
- **Hilos reales** en el panel izquierdo.
- **KSP con AGP 9**: `android.disallowKotlinSourceSets=false` en `gradle.properties` (necesario para las fuentes generadas por Room).

Pendiente inmediato:

1. Animaciones Lottie: carga/pensando, chat nuevo, adjuntar y entregar.
2. Probar adjuntar/marcar terminada **solo en una tarea de prueba**; nunca en el proyecto final real.
3. Revisar `compileSdk 36` (hoy 37).
4. 3 pruebas de usuario, informe de 15 secciones, PPT, APK y ZIP.

---

## 1. Repositorio

| Dato | Valor |
|---|---|
| Carpeta | `C:\2026-2\DISPOSITIVOS MOVILES 1\PROYECTO-FINAL` |
| GitHub | `https://github.com/LuisVilca19/Chat-Acade.git` |
| Rama | `main` |
| Último commit antes de este handoff | `9e6fd4c` |
| Estado | limpio, `main == origin/main` |
| Tag base | `v0-base` (app original) |
| Respaldo fuera del repo | `C:\2026-2\DISPOSITIVOS MOVILES 1\BACKUPS\APP-AV-base-2026-12-13.zip` |

**No están en Git:** `local.properties`, `GUIAFINAL.pdf`, `server/.env`, `server/node_modules`, `server/work`, `server/outbox`, `build/`, `.gradle/`, `.idea/`, `.kotlin/`.

---

## 2. Servidor desplegado

| Dato | Valor |
|---|---|
| URL | `https://64.23.229.136.nip.io` |
| Droplet | `64.23.229.136` (DigitalOcean, Ubuntu 24.04.5, 1 vCPU, 1 GB RAM, 33 GB) |
| Plan | $8/mes; 4 días ≈ $1.15; **destruir después de la expo** |
| App | `/opt/trazo`; usuario `trazo` |
| Servicio | `systemd` `trazo.service` (activo, reinicio automático) |
| Proxy | Caddy con Let's Encrypt; `server/Caddyfile` |
| LaTeX | TeX Live 2023 + `lmodern` + `latexmk` |
| Swap | 1 GB (`/swapfile`) |
| Firewall | UFW: 22, 80, 443 |
| Node | v22.24.0 |

**Variables en `/opt/trazo/.env` (no commitear):**

```env
PORT=8787
APP_TOKEN=<token de la app>
AI_BASE_URL=https://opencode.ai/inference/go/openai/v1
AI_API_KEY=<key de OpenCode Go>
AI_MODEL=deepseek-v4.1-flash
# AI_DAILY_LIMIT=20 (opcional; el código usa 20 por defecto)
```

- El `APP_TOKEN` se ingresa en **Ajustes → Servidor de informes** de la app (queda cifrado en el teléfono).
- La `AI_API_KEY` **solo** vive en el Droplet; nunca en el APK ni en el repo.
- La key de IA es de **7 días** y expira el **20/12/2026**. El PDF no depende de ella.

### Endpoints

| Método | Ruta | Función |
|---|---|---|
| GET | `/health` | Público |
| GET | `/v1/sample` | Ficha de ejemplo |
| POST | `/v1/outline` | IA: estructura, secciones, requisitos, riesgos, preguntas |
| POST | `/v1/draft` | IA: redacta secciones en Markdown |
| POST | `/v1/compile` | LaTeX: plantilla + secciones → PDF |
| GET | `/files/:id.pdf` | Descarga del PDF (requiere token) |

Todos menos `/health` requieren `Authorization: Bearer <APP_TOKEN>`.

### Resultados de las pruebas

- `/v1/outline`: 2.370 tokens.
- `/v1/draft`: 7 secciones, 4.309 tokens.
- `/v1/compile`: PDF de **165 KB**, 9 páginas.
- Go: `billing_source: go`; costo del test ~$0.005.
- **Uso del plan Go: 49 % mensual ya consumido** antes del test; 14 % rolling. Cuidar el consumo.
- El modelo correcto de Go es `deepseek-v4.1-flash`; la base de **Console** (`/inference/openai/v1`) cobra saldo y falla con “balance empty”. La base correcta es `/inference/go/openai/v1`.

### Comandos útiles

```powershell
ssh -i "$env:USERPROFILE\.ssh\id_ed25519" root@64.23.229.136
systemctl status trazo
journalctl -u trazo -n 80 --no-pager
curl -s https://64.23.229.136.nip.io/health
```

Despliegue de cambios del servidor:

```powershell
$env:GIT_TERMINAL_PROMPT=0
tar --exclude=node_modules --exclude=work --exclude=outbox --exclude=.env `
  -czf "$env:TEMP\opencode\trazo-server.tar.gz" -C "server" .
scp -i "$env:USERPROFILE\.ssh\id_ed25519" `
  "$env:TEMP\opencode\trazo-server.tar.gz" root@64.23.229.136:/tmp/
ssh -i "$env:USERPROFILE\.ssh\id_ed25519" root@64.23.229.136 `
  "tar -xzf /tmp/trazo-server.tar.gz -C /opt/trazo && chown -R trazo:trazo /opt/trazo && systemctl restart trazo"
```

---

## 3. IA y prompts

- Proveedor: **OpenCode Go**.
- Base: `https://opencode.ai/inference/go/openai/v1`.
- Modelo fijo: `deepseek-v4.1-flash`. La app **no elige** modelo.
- Headers que envía el servidor: `User-Agent: trazo-server/0.1`, `x-opencode-session: trazo-task-<id>`.
- `/v1/outline` devuelve: `summary`, `title`, `subtitle`, `workType`, `designBase`, `requiresSources`, `length`, `tone`, `sections`, `requirements`, `risks`, `questions`.
- `/v1/draft` devuelve: `sections: [{ title, content }]` en Markdown.
- Límites: `max_tokens` 3.000 (outline) y 9.000 (draft); timeout 150 s; caché 1 h; 20 llamadas/día.
- El PDF se arma con las plantillas copiadas en `server/templates/formal` y `casual`.
- La plantilla **formal** está probada; la **casual** está copiada pero no probada.
- DOCX/PPTX no implementados; en la ficha aparecen como “pronto”.

---

## 4. App Android

- Kotlin + Jetpack Compose + Material 3.
- `minSdk 26`, `compileSdk 37`, `targetSdk 37` (la guía pide `compileSdk 36`; revisar).
- 4 pestañas: **Inicio · Espacios · Asistente · Ajustes**.
- Tema UNAM con modo claro/oscuro y fuentes Philosopher + Mulish.
- Asistente con paneles **Hilos** (mock) y **Ficha** (WorkSpec).
- Chat con IA: mensajes usuario/asistente, `/v1/outline`, ficha actualizada, `/v1/draft`, `/v1/compile`, descarga del PDF y vista previa.
- Ajustes: URL y token del servidor, “Probar” (`/health`).
- PDF: visor propio con `PdfRenderer`; recibe archivo local (`localFile`).
- Botones **Adjuntar** y **Marcar terminada** implementados; **no probados** sobre el proyecto final real.
- Mensajes y ficha usan `rememberSaveable` (sobreviven rotación, **no cierre de app**). El panel de Hilos sigue siendo de ejemplo.
- La tarjeta “Vista previa del plan” es **estática**; no usa todavía `requirements/risks/questions` del outline.
- Archivos clave:
  - `app/src/main/java/com/example/aulavirtualr/ui/screens/assistant/AssistantScreen.kt`
  - `app/src/main/java/com/example/aulavirtualr/data/remote/ai/AiApi.kt`
  - `app/src/main/java/com/example/aulavirtualr/ui/screens/settings/SettingsScreen.kt`
  - `app/src/main/java/com/example/aulavirtualr/data/local/TokenStore.kt`
  - `app/src/main/java/com/example/aulavirtualr/data/RepositoryProvider.kt`
  - `app/src/main/java/com/example/aulavirtualr/ui/screens/activity/PdfPreviewDialog.kt`
  - `server/src/ai.js`, `server/src/index.js`, `server/src/latex.js`, `server/src/spec.js`
  - `server/README.md`, `server/Caddyfile`, `server/trazo.service`
  - `docs/capturas/`

---

## 5. Rediseño del chat acordado

Máquina de estados:

| Estado | Contenido |
|---|---|
| **Vacío** | “Planifiquemos esta tarea” + eslogan centrados; composer centrado; 2–3 acciones |
| **Planeando** | Cabecera compacta fija; chat; composer abajo; preguntas de la IA si existen |
| **Plan listo** | Chat + checklist colapsable del plan sobre el composer |
| **Generando** | Progreso de draft/PDF; checklist visible |
| **PDF listo** | Tarjeta de documento: Ver / Adjuntar / Marcar terminada |

Decisiones:

1. **Vacío:** quitar “Hacer cronograma” y “Revisar rúbrica”; dejar **Analizar consigna** y agregar **Adjuntar proyecto** (tarea actual o selector).
2. **Primer mensaje:** transición de 250–300 ms; el hero sube, la cabecera compacta entra desde arriba, el composer baja, los mensajes aparecen.
3. **Cabecera compacta:** curso, título, fecha, estado; “Ver consigna” **desplegable**; ficha completa en el panel derecho.
4. **Composer:** barra inferior con **+** (Adjuntar tarea, Archivo, Foto, Voz), texto, micrófono y enviar.
5. **Preguntas de la IA:** tarjeta encima del composer, una pregunta a la vez, **Responder/Omitir**; cada respuesta queda como mensaje del chat y se guarda; al terminar, avanza el plan. **No colapsable.**
6. **Plan:** aparece **solo cuando el plan existe**, con pasos reales, progreso y checkboxes; **colapsable** para no tapar el chat. El “2 de 4” actual es mock y debe salir del estado real.
7. **Persistencia:** `ViewModel` + SQLite/Room para hilos, mensajes, ficha, respuestas y checklist; el servidor sigue stateless.

---

## 6. Pendientes, en orden

1. **Rediseño del chat + ViewModel + SQLite/Room** (prioridad; requisito de la guía).
2. **Hilos reales** en el panel izquierdo (Workspace).
3. **Probar Adjuntar / Marcar terminada** en una tarea de prueba; borrar el archivo después.
4. **DOCX** (opcional; hoy desactivado). PDF está completo.
5. **3 pruebas de usuario** y ajustes (sección 11 del informe).
6. **Informe de 15 secciones**, PPT, APK y ZIP.
7. Destruir el Droplet después de la expo.

### Requisitos de la guía aún por cerrar

- SQLite/Room (hoy no hay).
- `compileSdk 36` (hoy 37).
- ViewModel real (hoy `rememberSaveable`).
- `@Preview` de composables.
- Prueba en dispositivo físico (hay capturas; falta el registro formal).
- 3 usuarios.
- APK final + `.zip` con `.git`, sin `build/.gradle/.idea`, nombre `VILCA_LUIS_MOVILESII.zip`.
- Informe con declaración de uso de IA.
- La app aún se llama “Aula Virtual” y el paquete es `com.example.aulavirtualr`; el producto se llama **Trazo** (decisión pendiente).

### Riesgo de dominio

La base es una app del aula virtual; la guía prohíbe “apps de clase o variantes” y “listas de tareas/notas”. El producto se reencuadra como **planificador académico** (“Trazo”), pero conviene la confirmación del docente. El servidor y la IA no cambian el dominio.

---

## 7. Entregables y fechas

| Entregable | Detalle |
|---|---|
| Informe PDF | 15 secciones de la guía; Figma, navegación, modelo de datos, pantallas, recursos, pruebas, 3 usuarios, instalación, IA, conclusiones, referencias |
| Proyecto `.zip` | Proyecto completo + `.git` + README + APK en la raíz; sin `build`, `.gradle`, `.idea` |
| Presentación | PPT o apoyo visual con capturas/video del teléfono |
| Subida | **Jueves 17** |
| Expo | **Viernes 18** |

---

## 8. Comandos de la app

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
cd "C:\2026-2\DISPOSITIVOS MOVILES 1\PROYECTO-FINAL"
.\gradlew.bat assembleDebug
```

```powershell
$adb="$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb install -r "app\build\outputs\apk\debug\app-debug.apk"
```

---

## 9. Seguridad y costos

- No commitear `server/.env`, `local.properties`, `GUIAFINAL.pdf`.
- No poner la `AI_API_KEY` en el APK, en capturas ni en el chat.
- El `APP_TOKEN` es solo para el servidor; si se filtra, se rota en el Droplet y en Ajustes.
- El Droplet cuesta $8/mes (~$0.012/h). Destruirlo el viernes; **detenerlo no detiene el cobro**.
- La key de IA expira el 20/12; el plan Go ya está al 49 % mensual.
- La app mantiene el token de SIGEUN en el teléfono; el servidor nunca lo recibe.
