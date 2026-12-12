# Aula Virtual UNAM — App Android

Aplicación Android nativa para consultar cursos, tareas, materiales, compañeros, calificaciones y calendario del aula virtual SIGEUN.

## Funcionalidades actuales

- Login real con cuenta SIGEUN (token JWT de 4 horas).
- Logo propio como icono de la app y dentro de la interfaz.
- Saludo con nombres y apellidos del estudiante.
- Cursos reales del periodo activo.
- Detalle de curso con semanas y actividades.
- Pestaña **Compañeros** con nombre completo y código.
- Pestaña **Calificaciones** con notas por unidad/semana.
- Detalle de calificación con comentario del docente, fecha de entrega y archivos.
- Pestaña **Asistencia** con resumen, calendario y faltas.
- Cálculo del 20 % de faltas sobre las sesiones programadas, con ritmo actual y faltas restantes.
- Calendario mensual con puntos por día y detalle de entregas.
- Conciliación de estados con las actividades de la semana actual y anterior.
- Sincronización completa de estados en segundo plano (una vez cada 24 h).
- Tareas recién publicadas visibles aunque el calendario las omita.
- El estado se actualiza al abrir una tarea.
- **Mis Recursos**: subida de archivos al aula virtual con verificación contra `obtenerArchivos`.
- Animaciones Lottie: `logo_intro_animation.json` y `logo_loading_loop.json`.
- Sonido de entrada generado en `res/raw/entry_chime.wav`.
- Caché de Mis Recursos durante 10 minutos para evitar recargar la lista completa.
- Búsqueda de archivos por nombre en Mis Recursos y en el selector de tareas.
- **Tu Trabajo** en tareas: adjuntar archivos de Mis Recursos, verificar la entrega y marcar como completada.
- Subida de un archivo nuevo directamente desde el selector de la tarea.
- Actualización inmediata de la tarea, Inicio, Tareas y Calendario después de entregar.
- El estado de entregado se guarda y no se revierte por una respuesta vieja del calendario.
- Vista previa del PDF adjunto dentro de la app, incluso si la tarea ya está completada.
- Vista previa de PDFs también desde Mis Recursos.
- Visor PDF con fondo claro propio, independiente del tema oscuro del sistema.
- DOC, DOCX, PPT, PPTX, ZIP y RAR se abren con la app externa del dispositivo.
- Doble confirmación antes de entregar o cerrar una tarea.
- Splash de entrada con Lottie, logo animado y sonido opcional.
- Loader con logo animado para la carga inicial y de recursos.
- Sonido de inicio activado por defecto, con opción en Ajustes.
- Varias cuentas guardadas con DNI completo y contraseña cifrada.
- Sugerencias de DNI al escribir y autocompletado sin iniciar sesión.
- Aviso de guardar contraseña con temporizador visual de 10 segundos.
- Gestión de cuentas guardadas y opción de olvidarlas en Ajustes.
- Tema oscuro puro y minimalista.
- Dock flotante con Inicio, Cursos, Tareas y Calendario.
- Dock visible también en curso y detalle de tarea; Inicio siempre accesible.
- Navegación con conservación de scroll, pestaña del curso, semana expandida y posición exacta al volver de una tarea.
- Ajustes accesible desde el engranaje superior.
- Modo demo con datos de ejemplo.

## Pendiente

- Eliminar archivos de Mis Recursos desde la app.
- Subida por link.
- Prueba real del flujo de entrega en una tarea pendiente.
- Caché persistente del dashboard para que el primer inicio sea instantáneo.
- Notificaciones de vencimientos.
- Descarga y visor de PDFs.
- Asistente de IA.

> La subida de tareas no está implementada todavía. No se ha enviado ninguna entrega desde la app.

## Stack

- Kotlin + Jetpack Compose + Material 3
- Navigation Compose
- OkHttp + Kotlinx Serialization
- EncryptedSharedPreferences para el token
- `minSdk 26`, `compileSdk 37`, `targetSdk 37`

## Abrir el proyecto

1. Abre Android Studio.
2. **Open** → selecciona `APP-AV\APP`.
3. Sincroniza Gradle.
4. Conecta el celular con depuración USB.
5. Run ▶.

## Compilar desde consola

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
cd "C:\2026-2\DISPOSITIVOS MOVILES 1\APP-AV\APP"
.\gradlew.bat assembleDebug
```

APK:

```
app\build\outputs\apk\debug\app-debug.apk
```

## Integración con SIGEUN

- Base: `https://sigeun.unam.edu.pe/api/`
- Login: `POST /auth/login` con `usuario`, `password` y `modulo=URA_MODAULA`.
- Token: JWT con `expires_in=14400` (4 h).
- Cursos: `GET /aulaVirtual/obtenerCursos/{dni}/{periodo}`.
- Curso: `GET /aulaVirtual/obtenerDatosCurso/{hashedId}`.
- Semanas: `POST /aulaVirtual/obtenerTemasCursoEst`.
- Actividades: `POST /aulaVirtual/obtenerActividadesTemaCursoEst`.
- Detalle: `GET /aulaVirtual/actividades/obtenerDetallesActividad/{id}`.
- Recursos: `GET /aulaVirtual/actividades/obtenerRecursosActividad/{id}`.
- Calendario: `POST /aulaVirtual/calendario/actividades`.
- Compañeros: `GET /aulaVirtual/obtenerEstudiantes/{hashedId}`.
- Calificaciones: `GET /aulaVirtual/actividades/matrisNotas/{hashedId}/{pers}`.
- Feedback: `GET /aulaVirtual/tareas/getTareasActividad/{activityId}/{pers}`.
- Mis Recursos: `POST /aulaVirtual/files/obtenerArchivos` con `{id, url}`.
- Subir recurso: `POST /aulaVirtual/files/subirArchivos` multipart con `archivos`, `IdPerson` y `url`.
- Adjuntar y entregar: `POST /aulaVirtual/tareas/responderActividad`.
- Cerrar tarea: `POST /aulaVirtual/tareas/actualizarEstadoActividadRespuesta`.
- Quitar archivo de tarea: `DELETE /aulaVirtual/tareas/deleteFile/{iActRespArchId}`.
- Descarga de archivos: `GET https://sigeun.unam.edu.pe/storage/{address}`.
- Asistencia: `GET /ura/estudiante/getAsistenciaEstudianteCurso/{codigoEstudiante}/{codigoCurso}/{periodo}`.

El adaptador descarta datos sensibles del docente (DNI, IP, MAC) y no guarda la contraseña. Las peticiones se espacian para evitar el error 429 del servidor.

## Notas

- El token se guarda cifrado; al expirar hay que iniciar sesión otra vez.
- El calendario se usa para fechas y eventos; el estado de entrega se toma de las actividades del curso.
- Al cargar Inicio/Tareas se concilian la semana actual y la anterior.
- Después se ejecuta una sincronización completa en segundo plano: recorre todos los cursos y semanas y actualiza todas las tareas.
- El estado corregido se guarda por 7 días (por ID y por curso + título + fecha) para que no vuelva a rojo al reiniciar.
- La sincronización completa se repite como máximo una vez cada 24 h.
- “Añadir” en una tarea ya registra la entrega; el botón “Marcar como tarea completada” es un cierre aparte.
- Al verificar la entrega, la app marca la tarea como completada localmente y actualiza el dashboard, sin esperar al calendario.
- La app pide confirmación doble antes de entregar o cerrar.
- Las cuentas guardadas usan `EncryptedSharedPreferences` y Android Keystore; los backups están desactivados.
- La app es de uso personal; no se publica en tiendas.
