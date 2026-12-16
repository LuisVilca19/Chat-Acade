# API de SIGEUN — Endpoints, tipos y contexto

**Proyecto:** Trazo (AulaVirtualR)  
**Fecha:** 15 de diciembre de 2026  
**Fuente de verdad:** código actual en `app/src/main/java/com/example/aulavirtualr/data/remote/sigeun/`  
**Para:** cualquier agente o desarrollador que necesite consumir SIGEUN desde la app sin releer todo el repositorio.

---

## 0. Resumen para agentes

- La app consume SIGEUN en **`https://sigeun.unam.edu.pe/api/`** con JSON.
- El login devuelve **dos tokens**:
  - token de aula (`URA_MODAULA`) para casi todo;
  - token de estudiante (`URA_MODESTUD`) que se usa como override en asistencia.
- La mayoría de endpoints requieren **`Authorization: Bearer <token>`**.
- El cliente **no usa Retrofit**: usa OkHttp + kotlinx.serialization dentro de `SigeunApi.kt`.
- Los DTO viven en `SigeunDtos.kt`; los mapeos a modelos de la app en `SigeunMapper.kt`; los parsers de respuestas dinámicas en `SigeunParsers.kt`.
- La capa que usan las pantallas es `SigeunAulaRepository.kt` (implementa `AulaRepository`). **Preferir el repositorio antes que llamar a `SigeunApi` directamente**.
- La IA de Trazo **no** llama a SIGEUN. El único que tiene el token de SIGEUN es la app, cifrado en `TokenStore`. El servidor de IA (`/opt/trazo`) nunca recibe ese token.
- **Acciones críticas:** `respondActivity` (entrega la respuesta), `updateTaskClosure` (cierra/reabre la tarea) y `uploadRepositoryFile` (sube el archivo a Mis Recursos). No probarlas en la tarea real del proyecto final; usar una tarea de prueba.
- En una prueba real de diciembre, `respondActivity` devolvió **HTTP 500 `Server Error`** después de que la subida a Mis Recursos sí funcionara. El PDF quedó huérfano en Mis Recursos y la tarea **no** se marcó como entregada. La app ya tiene un bloqueo síncrono y un checkbox de confirmación para evitar dobles envíos.

---

## 1. Mapa del código

| Archivo | Responsabilidad |
|---|---|
| `data/remote/sigeun/SigeunApi.kt` | Cliente HTTP: paths, headers, auth, cookies, reintentos, errores, descarga y subida de archivos. |
| `data/remote/sigeun/dto/SigeunDtos.kt` | DTO `@Serializable` de request y response. |
| `data/remote/sigeun/SigeunMapper.kt` | Conversión DTO → modelos de dominio (`Course`, `Week`, `Activity`, `Resource`, `RepositoryFile`, etc.) y parsers de fechas/colores. |
| `data/remote/sigeun/SigeunParsers.kt` | Parsers de respuestas dinámicas (`JsonElement`): participantes, asistencia, notas, feedback. |
| `data/repository/SigeunAulaRepository.kt` | Orquestación, cachés, login, flujos de negocio y métodos que consumen las pantallas. |
| `data/repository/AulaRepository.kt` | Interfaz de repositorio que usan los ViewModels/pantallas. |
| `data/model/Models.kt` | Modelos de dominio (`Course`, `Week`, `Activity`, `ActivityDetail`, `RepositoryFile`, `TaskAttachments`, etc.). |
| `data/local/TokenStore.kt` | Persistencia cifrada de tokens, perfil, periodo, tema y configuración del servidor de Trazo. |

---

## 2. Convenciones de red

### 2.1 Base URL

| Uso | URL |
|---|---|
| API | `https://sigeun.unam.edu.pe/api/` |
| Archivos de storage | `https://sigeun.unam.edu.pe/storage/{address}` |

### 2.2 Headers

Por defecto en llamadas autenticadas:

```http
Accept: application/json
User-Agent: AulaVirtualApp/0.1 (Android)
Authorization: Bearer <token>
x-xsrf-token: <cookie XSRF-TOKEN decodificada>
```

- El token se lee de `TokenStore` (`tokenStore.token()`), salvo en asistencia, que usa `studentToken() ?: token()`.
- El cookie jar es en memoria (`InMemoryCookieJar`); guarda cookies de respuesta y lee `XSRF-TOKEN` para `x-xsrf-token`.
- Las llamadas de login no envían `Authorization`.
- `getAttendance` agrega además `Accept`, `Content-Type`, `Referer` y un `User-Agent` de Chrome.
- `uploadRepositoryFile` agrega `Accept`, `Referer` y `User-Agent` de Chrome.
- `downloadStorageFile` intenta primero con `Authorization`; si recibe 401/403, reintenta sin auth.

### 2.3 Cliente HTTP

| Parámetro | Valor |
|---|---|
| Connect timeout | 20 s |
| Read timeout | 30 s |
| Call timeout | 45 s |
| Throttle entre requests | 350 ms (`Mutex`) |
| Reintento 429 | Hasta 2 veces, espera 800 ms y 1600 ms |
| JSON | `ignoreUnknownKeys = true`, `isLenient = true`, `explicitNulls = false`, `coerceInputValues = true` |

### 2.4 Autenticación y sesión

Flujo de login (`SigeunAulaRepository.login`):

1. `POST auth/loginTwoFactorAuthentication` con `{ usuario, password }`.
   - Si `data.mod2FA == 1`, lanza `TwoFactorRequiredException`.
2. `POST auth/login` módulo `URA_MODAULA`.
   - Si `access_token` viene vacío, lanza `SigeunApiException(401, "Credenciales inválidas")`.
   - Guarda token de aula con `expires_in`.
3. `POST auth/login` módulo `URA_MODESTUD`.
   - Si devuelve token, guarda el token de estudiante. Si falla, continúa sin él.
4. `GET obtenerInfoCredencial`.
   - Extrae `persId` (acepta número o string), DNI, `estudId`, `studentCode`, nombre completo.
5. `GET getSemestres`.
   - Elige el primer semestre con `iControlEstado == 1 && bPregrado == 1`; fallback `20262`.
6. Guarda todo en `TokenStore` y limpia cachés/estados.

**Errores de sesión:** HTTP 401/403 lanza `SessionExpiredException` en llamadas autenticadas normales. Las llamadas de login/two-factor usan `treatServerErrorAsSession = false`, así que un 401 se expone como `SigeunApiException` con el texto del body.

### 2.5 Errores

| Excepción | Cuándo |
|---|---|
| `SessionExpiredException` | 401/403 en endpoint autenticado (`treatServerErrorAsSession = true`). |
| `TwoFactorRequiredException` | `loginTwoFactorAuthentication` devuelve `data.mod2FA == 1`. |
| `SigeunApiException(statusCode, message)` | HTTP no exitoso, JSON inválido, respuesta de subida inválida, etc. El mensaje es el body truncado a 300 caracteres o `Error <code>`. |
| `IllegalStateException` | Errores de negocio en la app (por ejemplo, archivo no confirmado). |

### 2.6 Formatos

| Dato | Formato / convención |
|---|---|
| Fecha-hora | `yyyy-MM-dd HH:mm:ss[.SSS]`, parseado con `parseSigeunDateTime`. Si no coincide, `null`. |
| Fecha | `yyyy-MM-dd` (`parseSigeunDate`). |
| Hora de subida serializada | `yyyy-MM-dd HH:mm:ss.SSS` (`RepositoryFile.toDto`). |
| Color | Hex `#RRGGBB` o `RRGGBB`; default `0xFF1E3A8A`. |
| Tamaño de archivo | `cPeso` viene como `String?` (puede usar coma decimal); se normaliza a `Double` en KB. |
| Booleanos de API | Suelen venir como `Int` 0/1 (`bEstadoActivo`, `active`, `validated`, etc.). |
| `iPersId` en perfil | `JsonElement?` porque la API puede devolver número o string. |

### 2.7 Mapeos de dominio

Actividad (`mapActivityType`):

| `iTiposActividadesId` | `ActivityType` |
|---|---|
| 1 | `TAREA` |
| 2 | `EXAMEN` |
| 4 | `FORO` |
| 5 | `MATERIAL` |
| otro | `OTRO` |

Estado (`mapActivityStatus`):

| Texto de API (`cEstadoActividadEstud`) | `ActivityStatus` |
|---|---|
| `COMPLETO` | `COMPLETO` |
| `NO ENTREGADO` | `NO_ENTREGADO` |
| `VENCIDO` | `VENCIDO` |
| otro / vacío | `PENDIENTE` |

Tipos por nombre (para calendario cuando no hay `typeId`): `TAREA`, `EVALUACIÓN/CUESTIONARIO` o `EVALUACION/CUESTIONARIO` → `EXAMEN`, `FORO`, `MATERIAL`, otro → `OTRO`.

---

## 3. Flujos principales

### 3.1 Login

```text
POST auth/loginTwoFactorAuthentication
  └─ data.mod2FA == 1 → TwoFactorRequiredException
POST auth/login (URA_MODAULA) → token de aula
POST auth/login (URA_MODESTUD) → token de estudiante (opcional)
GET  obtenerInfoCredencial → persId, estudId, DNI, código, nombre
GET  getSemestres → periodo activo
TokenStore.saveToken / saveStudentToken / saveProfile
```

### 3.2 Cursos → semanas → actividades

```text
GET  aulaVirtual/obtenerCursos/{dni}/{period}
POST aulaVirtual/obtenerTemasCursoEst { code, pers } → semanas y currentWeek
POST aulaVirtual/obtenerActividadesTemaCursoEst { iSecuActId, code, pers }
GET  aulaVirtual/actividades/obtenerDetallesActividad/{activityId}
GET  aulaVirtual/actividades/obtenerRecursosActividad/{activityId} (fallback)
```

`id` de curso en la app es el **`hashedId`** de `CourseDto`, no el `iCurricCursoId` numérico. `Course.rawCode` conserva el código original (`cCurricCursoCod`).

### 3.3 Calendario

```text
GET  aulaVirtual/obtenerCursos/{dni}/{period}
POST aulaVirtual/calendario/actividades { iAnio, iMes, iPersId, iControlCicloAcad }
```

- Se consultan 6 meses: `[-3 .. +2]` desde el mes actual.
- Se cruzan eventos con cursos por `hashedId`, `curricCursoId` o nombre del curso.
- Solo se conservan `TAREA` y `EXAMEN`.
- Si todos los meses fallan, fallback: cargar actividades de los cursos.

### 3.4 Entrega de una tarea (flujo crítico)

```text
POST aulaVirtual/files/subirArchivos (multipart)
  → { file: String? } y el archivo aparece en Mis Recursos
POST aulaVirtual/files/obtenerArchivos { id: persId, url: null }
  → confirmar el archivo nuevo por id/nombre
GET  aulaVirtual/actividades/obtenerDetallesActividad/{activityId}
  → groupId
POST aulaVirtual/tareas/responderActividad
  { actividadId, estudId, persId, archivo: [RepositoryFileDto], iGrupoId }
  → ApiActionResult { validated, mensaje, data }
```

- `validated == true` → la app actualiza el dashboard a `ActivityStatus.COMPLETO`.
- El **cierre** es un paso aparte: `POST aulaVirtual/tareas/actualizarEstadoActividadRespuesta` con `estadoCierre = 1`.
- `uploadRepositoryFile` por sí solo **no entrega**; solo sube a Mis Recursos.
- Si `respondActivity` falla después de subir, el archivo queda en Mis Recursos y la tarea no se marca entregada. La app ahora muestra esa aclaración.

### 3.5 Asistencia

```text
GET ura/estudiante/getAsistenciaEstudianteCurso/{studentCode}/{courseCode}/{period}
  → List<AttendanceDayDto> [{ dia, estado }]
```

- Usa `studentToken` si existe; si no, el token de aula.
- `courseCode` es `Course.rawCode`; si está vacío, se rellena con `code.padEnd(20, ' ')`.
- `estado`: 0 ausente, 1 presente, 2 pendiente, 3 feriado/no dictado, 4 clase futura.

---

## 4. Catálogo de endpoints

| # | Método | Path (bajo `/api/`) | Auth | Función en `SigeunApi` | Respuesta | Tipo |
|---|---|---|---|---|---|---|
| 1 | POST | `auth/loginTwoFactorAuthentication` | No | `checkTwoFactor` | `TwoFactorResponse` | DTO |
| 2 | POST | `auth/login` | No | `login` | `LoginResponse` | DTO |
| 3 | GET | `obtenerInfoCredencial` | Sí | `getProfile` | `ProfileDto` | DTO |
| 4 | GET | `getSemestres` | Sí | `getSemesters` | `List<SemesterDto>` | DTO |
| 5 | GET | `aulaVirtual/obtenerCursos/{dni}/{period}` | Sí | `getCourses` | `CoursesResponse` | DTO |
| 6 | GET | `aulaVirtual/obtenerDatosCurso/{hashedId}` | Sí | `getCourseDetail` | `CourseDetailResponse` | DTO |
| 7 | POST | `aulaVirtual/obtenerTemasCursoEst` | Sí | `getThemes` | `ThemesResponse` | DTO |
| 8 | POST | `aulaVirtual/obtenerActividadesTemaCursoEst` | Sí | `getActivities` | `ActivitiesResponse` | DTO |
| 9 | GET | `ura/estudiante/getAsistenciaEstudianteCurso/{studentCode}/{courseCode}/{period}` | Sí* | `getAttendance` | `List<AttendanceDayDto>` | DTO |
| 10 | GET | `aulaVirtual/obtenerEstudiantes/{courseId}` | Sí | `getParticipants` | `JsonElement` | Dinámico |
| 11 | GET | `aulaVirtual/actividades/matrisNotas/{courseId}/{persId}` | Sí | `getGrades` | `GradesResponse` | DTO mixto |
| 12 | GET | `aulaVirtual/tareas/getTareasActividad/{activityId}/{persId}` | Sí | `getSubmission` y `getTaskAttachments` | `JsonElement` / `TaskAttachmentsResponse` | Dos métodos |
| 13 | POST | `aulaVirtual/tareas/responderActividad` | Sí | `respondActivity` | `ApiActionResult` | DTO |
| 14 | POST | `aulaVirtual/tareas/actualizarEstadoActividadRespuesta` | Sí | `updateTaskClosure` | `ApiActionResult` | DTO |
| 15 | DELETE | `aulaVirtual/tareas/deleteFile/{attachmentId}` | Sí | `deleteTaskFile` | `ApiActionResult` | DTO |
| 16 | GET | `https://sigeun.unam.edu.pe/storage/{address}` | Bearer opcional | `downloadStorageFile` | Archivo binario | `File` |
| 17 | GET | `aulaVirtual/actividades/obtenerDetallesActividad/{activityId}` | Sí | `getActivityDetail` | `ActivityDetailDto` | DTO |
| 18 | GET | `aulaVirtual/actividades/obtenerRecursosActividad/{activityId}` | Sí | `getResources` | `ResourcesResponse` | DTO |
| 19 | POST | `aulaVirtual/files/obtenerArchivos` | Sí | `getRepositoryFiles` | `List<RepositoryFileDto>` | DTO |
| 20 | POST | `aulaVirtual/files/subirArchivos` | Sí | `uploadRepositoryFile` | `UploadFileResponse` | DTO multipart |
| 21 | GET | `aulaVirtual/actividades/obtenerTiposActividad` | Sí | `getActivityTypes` | `List<ActivityTypeDto>` | DTO |
| 22 | POST | `aulaVirtual/calendario/actividades` | Sí | `getCalendarActivities` | `List<CalendarActivityDto>` | DTO |

\* Asistencia usa `studentToken` si existe; si no, el token de aula. Ver detalle.

---

## 5. Detalle por endpoint

### 5.1 `POST auth/loginTwoFactorAuthentication`

**Contexto:** se llama antes del login para saber si la cuenta exige 2FA. No autenticado.

**Request (`LoginRequest`):**

```json
{
  "usuario": "String",
  "password": "String",
  "modulo": "URA_MODAULA"
}
```

**Response (`TwoFactorResponse`):**

```json
{
  "error": "Boolean?",
  "msg": "String?",
  "data": {
    "2FA": "Boolean?",
    "mod2FA": "Int?"
  }
}
```

**Uso en la app:** si `data.mod2FA == 1`, lanza `TwoFactorRequiredException`. Cualquier fallo de esta llamada se ignora con `runCatching`; el login sigue.

---

### 5.2 `POST auth/login`

**Contexto:** obtiene tokens. Se llama dos veces:
- `modulo = "URA_MODAULA"` → token de aula.
- `modulo = "URA_MODESTUD"` → token de estudiante para asistencia.

**Request (`LoginRequest`):** `{ usuario, password, modulo }`.

**Response (`LoginResponse`):**

```json
{
  "access_token": "String",
  "token_type": "String?",
  "expires_in": "Long (segundos)",
  "passSameToUser": "Boolean?",
  "perfiles": [
    {
      "iPerfilModuloId": "Int?",
      "iPerfilId": "Int?",
      "cPerfilCodigo": "String?",
      "cPerfilNombre": "String?",
      "cModuloCodigo": "String?",
      "iCredPerfilId": "Int?"
    }
  ]
}
```

**Uso en la app:** guarda `access_token` y `expires_in` en `TokenStore`; el token de estudiante es opcional. Si el token de aula viene vacío, lanza `SigeunApiException(401, "Credenciales inválidas")`.

---

### 5.3 `GET obtenerInfoCredencial`

**Contexto:** perfil de la credencial autenticada. Se usa en login y en `ensureProfile` si faltan datos locales.

**Response (`ProfileDto`):**

```json
{
  "iCredId": "Int?",
  "cCredUsuario": "String?",
  "iPersId": "JsonElement? (número o string)",
  "grl_persona": {
    "cPersNombre": "String?",
    "cPersPaterno": "String?",
    "cPersMaterno": "String?",
    "cPersDocumento": "String?"
  },
  "estudiante": [
    {
      "iEstudId": "Int?",
      "cEstudCodUniv": "String?",
      "iPersId": "JsonElement?",
      "iCarreraId": "Int?",
      "iCurricId": "Int?",
      "cEstudSemeUlti": "String?"
    }
  ]
}
```

**Uso:** `persIdInt()` toma `iPersId` o, si falla, el `iPersId` del primer estudiante. Se guarda nombre completo, DNI (`cCredUsuario`), código de estudiante, `estudId`, `persId`.

---

### 5.4 `GET getSemestres`

**Contexto:** catálogo de periodos académicos.

**Response (`List<SemesterDto>`):**

```json
[
  {
    "iControlCicloAcad": "Int",
    "iControlEstado": "Int?",
    "bPregrado": "Int?"
  }
]
```

**Uso:** en login se elige el primer semestre con `iControlEstado == 1 && bPregrado == 1`; si falla, `20262`.

---

### 5.5 `GET aulaVirtual/obtenerCursos/{dni}/{period}`

**Contexto:** cursos del estudiante en el periodo. `dni` y `period` van en path, URL-encoded con `Uri.encode`.

**Response (`CoursesResponse`):**

```json
{
  "cursos_docente": "List<CourseDto>?",
  "cursos_estudiante": [
    {
      "cCurricCursoCod": "String?",
      "cCurricCursoDsc": "String?",
      "iSeccionId": "Int?",
      "iMatricDetCredCurso": "Int?",
      "iMatricDetHrsTcurso": "Int?",
      "iMatricDetHrsPcurso": "Int?",
      "iMatricDetId": "Int?",
      "cMatricDetSeccion": "String?",
      "iControlCicloAcad": "Int?",
      "iCurricCursoId": "Int?",
      "iTotalMatriculados": "Int?",
      "cDocente": "String?",
      "iDocenteId": "Int?",
      "cColorTema": "String?",
      "hashedId": "String?"
    }
  ]
}
```

**Uso:** la app toma `cursos_estudiante`, mapea a `Course` y **descarta** los que tienen `hashedId` vacío (`Course.id` es el `hashedId`). `Course.rawCode` guarda el código original.

---

### 5.6 `GET aulaVirtual/obtenerDatosCurso/{hashedId}`

**Contexto:** detalle del curso para completar datos y horarios.

**Response (`CourseDetailResponse`):**

```json
{
  "cCurso": [
    {
      "cCurricCursoCod": "String?",
      "cCurricCursoDsc": "String?",
      "iCurricDetHrsTcurso": "Int?",
      "iCurricDetHrsPCurso": "Int?",
      "nCurricDetCredCurso": "Int?",
      "cDocente": "String?",
      "cSeccion": "String?",
      "iTotMatriculados": "String?",
      "hasSilabo": "Int?",
      "cCarreraDsc": "String?",
      "iControlCicloAcad": "Int?",
      "iCurricCursoId": "Int?",
      "cColorTema": "String?"
    }
  ],
  "cHorarios": "JsonElement?"
}
```

**Uso:** toma el primer `cCurso`, lo mapea con `CourseDto` de caché como fallback. `iTotMatriculados` es string y se parsea con regex de dígitos. Si falla (excepto `SessionExpiredException`), el repositorio devuelve el curso de caché.

---

### 5.7 `POST aulaVirtual/obtenerTemasCursoEst`

**Contexto:** semanas/temas del curso y semana actual.

**Request (`ThemesRequest`):** `{ "code": "String", "pers": "Int" }` (`code` = id del curso; `pers` = `persId`).

**Response (`ThemesResponse`):**

```json
{
  "temas": [
    {
      "iSecuActId": "Int (id de semana)",
      "iSemSilActId": "String? (número de semana)",
      "iUniSilActId": "Int?",
      "iSiglaUniSilAct": "Int?",
      "cUnidad": "String?",
      "cDesUniSilAct": "String?",
      "cTema": "String?",
      "cResultado": "String?",
      "cMateriales": "String?"
    }
  ],
  "unidades": "JsonElement?",
  "iCurricCursosDetsGrupoId": "Int?",
  "currentWeek": {
    "iSemana": "Int?",
    "cUnidad": "String?",
    "fecha_ini": "String?",
    "fecha_fin": "String?"
  }
}
```

**Uso:** `ThemeDto.toDomain(currentWeek)` → `Week`. Solo la semana que coincide con `currentWeek.week` recibe `startDate`/`endDate`; el resto queda con fechas `null`.

---

### 5.8 `POST aulaVirtual/obtenerActividadesTemaCursoEst`

**Contexto:** actividades de una semana (tareas, exámenes, foros, materiales).

**Request (`ActivitiesRequest`):** `{ "iSecuActId": "Int", "code": "String", "pers": "Int" }`.

**Response (`ActivitiesResponse`):**

```json
{
  "actividades": [
    {
      "cEstadoActividad": "String?",
      "iPersId": "Int?",
      "cEstadoActividadEstud": "String?",
      "iActividadesId": "Int",
      "cActividadesTitulo": "String?",
      "cActividadesDsc": "String? (HTML)",
      "dActividadesEntrega": "String?",
      "dActividadesFin": "String?",
      "dActividadesPublicacion": "String?",
      "iTiposActividadesId": "Int?",
      "iTipEvaId": "Int?",
      "iCurricCursoId": "Int?",
      "iSecuActId": "Int?",
      "iControlCicloAcad": "Int?",
      "cTiposActividadesDsc": "String?"
    }
  ],
  "iCurricCursosDetsGrupoId": "Int?"
}
```

**Uso:** `ActivityDto.toDomain(courseId)` → `Activity`; `status = mapActivityStatus(studentStatus)`, `type = mapActivityType(typeId)`, `hasResources` true para `TAREA` y `MATERIAL`. El repositorio cachea y aplica estados `COMPLETO` guardados localmente.

---

### 5.9 `GET ura/estudiante/getAsistenciaEstudianteCurso/{studentCode}/{courseCode}/{period}`

**Contexto:** asistencia diaria del estudiante en un curso. Usa el **token de estudiante** si existe; si no, el token de aula.

**Headers extra:** `Accept`, `Content-Type`, `Referer: https://sigeun.unam.edu.pe/modulos/modestudiante/`, `User-Agent` de Chrome.

**Response (`List<AttendanceDayDto>`):**

```json
[
  { "dia": "yyyy-MM-dd", "estado": "Int?" }
]
```

**Uso:** `parseAttendance` mapea `estado`:

| `estado` | `AttendanceStatus` |
|---|---|
| 0 | `ABSENT` |
| 1 | `PRESENT` |
| 2 | `PENDING` |
| 3 | `HOLIDAY` |
| 4 | `FUTURE` |
| otro / null | `UNKNOWN` |

Luego `buildAttendanceSummary(courseId, records)` calcula presentes, faltas, pendientes, feriados, futuros, porcentaje y límite.

---

### 5.10 `GET aulaVirtual/obtenerEstudiantes/{courseId}`

**Contexto:** lista de participantes del curso.

**Response:** `JsonElement` (sin DTO fijo). `parseParticipants` acepta:
- un array JSON directo; o
- un objeto con cualquiera de las claves `data`, `estudiantes`, `alumnos` que contenga un array.

**Campos tolerados por participante:**

| Dato | Claves aceptadas |
|---|---|
| Nombres | `cPersNombre`, `cPersNombres`, `cEstudNombres`, `cEstudNombres_x` |
| Apellido paterno | `cPersPaterno`, `cEstudApellidos`, `cEstudApellidos_x` |
| Apellido materno | `cPersMaterno` |
| Código | `cMatricCodUniv`, `cEstudCodUniv`, `cCodUniv`, `cCodigo` |
| ID | `iPersId`, `iEstudId`; si no hay, `index + 1` |

**Uso:** `Participant(id, fullName, code, paternalSurname)`, deduplicado por código/id y ordenado por apellido y nombre (normalizado sin tildes).

---

### 5.11 `GET aulaVirtual/actividades/matrisNotas/{courseId}/{persId}`

**Contexto:** matriz de notas. El nombre del endpoint viene así en SIGEUN (`matrisNotas`, no `matrizNotas`).

**Response (`GradesResponse`):**

```json
{
  "box1": [
    { "<activityId>": "Nota (string/número/null)" }
  ],
  "box2": [
    { "header_X": "String JSON que contiene un array de cabeceras de actividades" }
  ]
}
```

**`header_X`:** string que se parsea con `Json.parseToJsonElement` como array de objetos. Cada cabecera admite:
- `iActividadesId` o `id` (obligatorio)
- `cActividadesTitulo`, `cTitulo`, `cNombre`
- `iUnidad` o `iUniSilActId`
- `iNumSemana` o `iSemSilActId`
- `iTiposActividadesId`

**Uso:** `parseGrades` cruza cada cabecera con `box1[0][activityId]`, arma `ActivityGrade` y ordena por unidad, semana y actividad. Si falta `header_X`, devuelve lista vacía.

---

### 5.12 `GET aulaVirtual/tareas/getTareasActividad/{activityId}/{persId}`

**Contexto:** respuesta/entrega de una actividad. **El mismo endpoint tiene dos métodos en `SigeunApi`:**
- `getSubmission(activityId, persId): JsonElement` → feedback de la entrega.
- `getTaskAttachments(activityId, persId): TaskAttachmentsResponse` → archivos y estado de cierre.

#### 5.12.1 `getSubmission` — `JsonElement`

`parseSubmission` acepta `data` como array (toma el primer objeto) u objeto.

**Campos tolerados:**

| Dato | Claves aceptadas |
|---|---|
| Nota | `nActivRptaNotaEval`, `nNota`, `nNotaTarea` |
| Comentario | `cObservacion`, `cComentario`, `cRetroalimentacion`, `cFeedback` |
| Fecha evaluación | `dtActivRptaEval`, `dFechaEntrega`, `dtEntrega` |
| Archivos | `json_archivos_respuestas` (array o string JSON) |

Cada archivo: `name` (`cNombre`, `cNombreArchivo`, `cArchivoNombre`, `nombre`), `sizeKb` (`cPeso`, coma → punto), `url` (`address`, `cRuta`, `cArchivoRuta`, `url`).

**Modelo:** `SubmissionFeedback(grade, comment, submittedAt, files)`.

#### 5.12.2 `getTaskAttachments` — `TaskAttachmentsResponse`

```json
{
  "validated": "Boolean",
  "mensaje": "String?",
  "data": [
    {
      "iActividadesId": "Int",
      "iActivRptaId": "Int?",
      "iActivRptaEstadoCierre": "Int?",
      "dtActivRptaEval": "String?",
      "nActivRptaNotaEval": "String?",
      "cObservacion": "String?",
      "cActRespArchArchivo": "String?",
      "iActRespArchId": "Int",
      "cNombre": "String?",
      "address": "String?",
      "files": "Int?",
      "cNombres": "String?"
    }
  ],
  "tipoTarea": "JsonElement?"
}
```

**Uso:** `TaskAttachmentsResponse.toDomain()` filtra `attachmentId > 0`, convierte cada uno a `TaskAttachment`, toma `closureState` del primer elemento y arma `TaskAttachments(attachments, closureState)`. `isClosed = closureState == 1`.

---

### 5.13 `POST aulaVirtual/tareas/responderActividad` — **ENTREGA**

**Contexto:** registra la respuesta/entrega de la actividad con los archivos ya subidos a Mis Recursos. **Es una acción real en SIGEUN.** No la ejecuta la IA; solo la app tras confirmación explícita.

**Request (`RespondActivityRequest`):**

```json
{
  "actividadId": "Int",
  "estudId": "Int",
  "persId": "Int",
  "archivo": [
    {
      "iArchivoId": "Int",
      "cNombre": "String?",
      "cTipo": "String?",
      "cPeso": "String? (KB)",
      "address": "String?",
      "dFechaSubida": "String? (yyyy-MM-dd HH:mm:ss.SSS)",
      "cUbicacion": "String?",
      "iCategoria": "Int?",
      "iPersId": "Int?",
      "bEstadoActivo": "Int?",
      "iProgramasAcadId": "Int?",
      "select": "Boolean (true)"
    }
  ],
  "iGrupoId": "Int (0 por defecto)"
}
```

**Response (`ApiActionResult`):**

```json
{
  "validated": "Boolean",
  "mensaje": "String?",
  "data": "JsonElement?"
}
```

**Uso:** el repositorio exige `persId > 0` y `estudId > 0`; si no, lanza `SigeunApiException(500, ...)`. Convierte `RepositoryFile` a DTO con `toDto()`. `TaskActionResult(response.validated, response.mensaje)`.

**Efecto en la app:** si `validated == true`, el dashboard marca la actividad como `COMPLETO`. El cierre formal es otra llamada.

**Riesgo observado:** en pruebas reales, `respondActivity` devolvió HTTP 500 `Server Error` **después** de que `uploadRepositoryFile` sí hubiera subido el archivo. El PDF quedó en Mis Recursos, pero la tarea no se entregó. El flujo actual de la app bloquea dobles envíos con una bandera síncrona y exige un checkbox de confirmación.

---

### 5.14 `POST aulaVirtual/tareas/actualizarEstadoActividadRespuesta` — CIERRE

**Contexto:** cierra o reabre la actividad (estado de cierre de la respuesta). No sube archivos ni registra la entrega por sí solo.

**Request (`UpdateTaskClosureRequest`):**

```json
{
  "actividadId": "Int",
  "estudId": "Int",
  "persId": "Int",
  "estadoCierre": "Int (1 = cerrar, 0 = reabrir)",
  "grupo": "Int (0 por defecto)"
}
```

**Response:** `ApiActionResult` (`validated`, `mensaje`, `data`).

**Uso:** `updateTaskClosure(activityId, close, groupId)` → `TaskActionResult`. Exige `estudId > 0` y `persId > 0`.

---

### 5.15 `DELETE aulaVirtual/tareas/deleteFile/{attachmentId}`

**Contexto:** elimina un archivo adjunto de la respuesta de una tarea. **No** elimina archivos de Mis Recursos; para eso no hay endpoint usado en la app.

**Response (`ApiActionResult`):**

```json
{ "validated": "Boolean", "mensaje": "String?", "data": "JsonElement?" }
```

**Uso:** `deleteTaskFile(attachmentId)` → `TaskActionResult`. Si el body no se puede decodificar, lanza `SigeunApiException(200, "Respuesta inválida al quitar el archivo: ...")`.

---

### 5.16 `GET https://sigeun.unam.edu.pe/storage/{address}` — descarga

**Contexto:** descarga un archivo de storage (recursos de actividad, adjuntos de tareas, etc.). No está bajo `/api/`.

**Comportamiento:**
1. Intenta con `Authorization: Bearer <token>`.
2. Si responde 401/403, reintenta **sin** auth.
3. Escribe el binario en `destination` y devuelve el `File`.

**Errores:** código no exitoso → `SigeunApiException(code, "No se pudo descargar el archivo.")`.

---

### 5.17 `GET aulaVirtual/actividades/obtenerDetallesActividad/{activityId}`

**Contexto:** detalle completo de la actividad (descripción, fechas, grupo, archivos, videos, links).

**Response (`ActivityDetailDto`):**

```json
{
  "iActividadesId": "Int",
  "cActividadesTitulo": "String?",
  "cActividadesDsc": "String? (HTML)",
  "dActividadesEntrega": "String?",
  "dActividadesFin": "String?",
  "dActividadesPublicacion": "String?",
  "iTiposActividadesId": "Int?",
  "iTipEvaId": "Int?",
  "iCurricCursoId": "Int?",
  "iSecuActId": "Int?",
  "iControlCicloAcad": "Int?",
  "iCurricCursosDetsGrupoId": "Int?",
  "cTipoActividad": "String?",
  "files": [
    {
      "iActividadesRecId": "Int?",
      "iActividadesId": "Int?",
      "iArchivoId": "Int?",
      "cNombre": "String?",
      "cTipo": "String?",
      "cPeso": "String?",
      "address": "String?"
    }
  ],
  "videos": "JsonElement?",
  "links": "JsonElement?",
  "hashedId": "String?"
}
```

**Uso:** el repositorio busca la actividad en la semana (`weekId`) para conservar su estado real; si no, mapea con `PENDIENTE`. Si `files` está vacío, consulta `obtenerRecursosActividad`. Devuelve `ActivityDetail(activity, descriptionHtml, resources, groupId)`.

---

### 5.18 `GET aulaVirtual/actividades/obtenerRecursosActividad/{activityId}`

**Contexto:** recursos de la actividad (fallback cuando el detalle no trae `files`).

**Response (`ResourcesResponse`):**

```json
{
  "files": [
    {
      "iActividadesRecId": "Int?",
      "iActividadesId": "Int?",
      "iArchivoId": "Int?",
      "cNombre": "String?",
      "cTipo": "String?",
      "cPeso": "String?",
      "address": "String?"
    }
  ],
  "videos": "JsonElement?",
  "links": "JsonElement?"
}
```

**Uso:** `ResourceDto.toDomain(activityId)` → `Resource(id, activityId, name, type, sizeKb, address)`. `sizeKb` convierte coma a punto; si no parsea, `0.0`.

---

### 5.19 `POST aulaVirtual/files/obtenerArchivos` — Mis Recursos

**Contexto:** lista los archivos del estudiante en Mis Recursos.

**Request (`RepositoryFilesRequest`):** `{ "id": "Int (persId)", "url": null }`.

**Response (`List<RepositoryFileDto>`):**

```json
[
  {
    "iArchivoId": "Int",
    "cNombre": "String?",
    "cTipo": "String?",
    "cPeso": "String? (KB)",
    "address": "String?",
    "dFechaSubida": "String?",
    "cUbicacion": "String?",
    "iCategoria": "Int?",
    "iPersId": "Int?",
    "bEstadoActivo": "Int?",
    "iProgramasAcadId": "Int?",
    "select": "Boolean (true)"
  }
]
```

**Uso:** `RepositoryFileDto.toDomain()` → `RepositoryFile`; `active = (active ?: 1) == 1`; `uploadedAt` se parsea con formato de fecha-hora. El repositorio cachea **10 minutos**; `force = true` omite la caché; reintenta 2 veces.

---

### 5.20 `POST aulaVirtual/files/subirArchivos` — Subir a Mis Recursos

**Contexto:** sube un archivo a Mis Recursos. **No entrega la tarea.** Es multipart/form-data.

**Form fields:**

| Campo | Valor |
|---|---|
| `archivos` | Archivo binario; nombre original del archivo; `Content-Type` = `mediaType` recibido (ej. `application/pdf`). |
| `IdPerson` | `persId` como string. |
| `url` | `""` (vacío). |

**Headers extra:** `Accept: application/json, text/plain, */*`, `Referer: https://sigeun.unam.edu.pe/modulos/modaulavirtual/`, `User-Agent` de Chrome.

**Response (`UploadFileResponse`):**

```json
{ "file": "String?" }
```

**Uso:** el repositorio solo invalida `repositoryFilesCache = null`; no usa el body. Si el body no es JSON válido, lanza `SigeunApiException(200, "Respuesta de subida inválida: ...")`.

---

### 5.21 `GET aulaVirtual/actividades/obtenerTiposActividad`

**Contexto:** catálogo de tipos de actividad.

**Response (`List<ActivityTypeDto>`):**

```json
[
  {
    "iTiposActividadesId": "Int",
    "cTiposActividadesDsc": "String?"
  }
]
```

**Uso:** está expuesto en `SigeunApi`, pero **`SigeunAulaRepository` no lo usa actualmente**; los tipos se mapean con los IDs fijos de `mapActivityType`.

---

### 5.22 `POST aulaVirtual/calendario/actividades`

**Contexto:** actividades del calendario para un mes y periodo.

**Request (`CalendarRequest`):**

```json
{
  "iAnio": "Int",
  "iMes": "Int",
  "iPersId": "Int",
  "iControlCicloAcad": "Int"
}
```

**Response (`List<CalendarActivityDto>`):**

```json
[
  {
    "id": "Int",
    "cActividadesTitulo": "String?",
    "cCurso": "String?",
    "cTiposActividadesDsc": "String?",
    "iTiposActividadesId": "Int?",
    "dActividadesEntrega": "String?",
    "dActividadesPublicacion": "String?",
    "cActividadesDsc": "String? (HTML)",
    "cEstadoActividadEstud": "String?",
    "iCurricCursoId": "Int?",
    "hashedId": "String?",
    "iControlCicloAcad": "Int?"
  }
]
```

**Uso:** `postRaw` + decodificación manual; si falla, `SigeunApiException(200, "Calendario inválido: ...")`. El repositorio consulta 6 meses (`-3..+2`), cruza con cursos, filtra `TAREA`/`EXAMEN`, ordena por fecha y cachea. Si todos los meses fallan, usa las actividades de los cursos como fallback.

---

## 6. DTOs y tipos

> Todos son `@Serializable`. Los campos con `?` son nullable. Las claves JSON entre comillas son el `@SerialName` real; el nombre Kotlin puede variar.

### 6.1 Login / perfil

- `LoginRequest(usuario: String, password: String, modulo: String = "URA_MODAULA")`
- `LoginResponse(access_token: String, token_type: String?, expires_in: Long, passSameToUser: Boolean?, perfiles: List<PerfilDto>)`
- `PerfilDto(iPerfilModuloId: Int?, iPerfilId: Int?, cPerfilCodigo: String?, cPerfilNombre: String?, cModuloCodigo: String?, iCredPerfilId: Int?)`
- `TwoFactorResponse(error: Boolean?, msg: String?, data: TwoFactorData?)`
- `TwoFactorData("2FA": Boolean?, mod2FA: Int?)`
- `ProfileDto(iCredId: Int?, cCredUsuario: String?, iPersId: JsonElement?, grl_persona: PersonaDto?, estudiante: List<EstudianteDto>)`
- `PersonaDto(cPersNombre: String?, cPersPaterno: String?, cPersMaterno: String?, cPersDocumento: String?)`
- `EstudianteDto(iEstudId: Int?, cEstudCodUniv: String?, iPersId: JsonElement?, iCarreraId: Int?, iCurricId: Int?, cEstudSemeUlti: String?)`
- `SemesterDto(iControlCicloAcad: Int, iControlEstado: Int?, bPregrado: Int?)`

### 6.2 Cursos / semanas / actividades

- `CoursesResponse(cursos_docente: List<CourseDto>?, cursos_estudiante: List<CourseDto>)`
- `CourseDto(cCurricCursoCod: String?, cCurricCursoDsc: String?, iSeccionId: Int?, iMatricDetCredCurso: Int?, iMatricDetHrsTcurso: Int?, iMatricDetHrsPcurso: Int?, iMatricDetId: Int?, cMatricDetSeccion: String?, iControlCicloAcad: Int?, iCurricCursoId: Int?, iTotalMatriculados: Int?, cDocente: String?, iDocenteId: Int?, cColorTema: String?, hashedId: String?)`
- `CourseDetailResponse(cCurso: List<CourseDetailDto>, cHorarios: JsonElement?)`
- `CourseDetailDto(cCurricCursoCod: String?, cCurricCursoDsc: String?, iCurricDetHrsTcurso: Int?, iCurricDetHrsPCurso: Int?, nCurricDetCredCurso: Int?, cDocente: String?, cSeccion: String?, iTotMatriculados: String?, hasSilabo: Int?, cCarreraDsc: String?, iControlCicloAcad: Int?, iCurricCursoId: Int?, cColorTema: String?)`
- `ThemesRequest(code: String, pers: Int)`
- `ThemesResponse(temas: List<ThemeDto>, unidades: JsonElement?, iCurricCursosDetsGrupoId: Int?, currentWeek: CurrentWeekDto?)`
- `ThemeDto(iSecuActId: Int, iSemSilActId: String?, iUniSilActId: Int?, iSiglaUniSilAct: Int?, cUnidad: String?, cDesUniSilAct: String?, cTema: String?, cResultado: String?, cMateriales: String?)`
- `CurrentWeekDto(iSemana: Int?, cUnidad: String?, fecha_ini: String?, fecha_fin: String?)`
- `ActivitiesRequest(iSecuActId: Int, code: String, pers: Int)`
- `ActivitiesResponse(actividades: List<ActivityDto>, iCurricCursosDetsGrupoId: Int?)`
- `ActivityDto(cEstadoActividad: String?, iPersId: Int?, cEstadoActividadEstud: String?, iActividadesId: Int, cActividadesTitulo: String?, cActividadesDsc: String?, dActividadesEntrega: String?, dActividadesFin: String?, dActividadesPublicacion: String?, iTiposActividadesId: Int?, iTipEvaId: Int?, iCurricCursoId: Int?, iSecuActId: Int?, iControlCicloAcad: Int?, cTiposActividadesDsc: String?)`
- `ActivityDetailDto(... files: List<ResourceDto>, videos: JsonElement?, links: JsonElement?, hashedId: String?)`
- `ResourceDto(iActividadesRecId: Int?, iActividadesId: Int?, iArchivoId: Int?, cNombre: String?, cTipo: String?, cPeso: String?, address: String?)`
- `ResourcesResponse(files: List<ResourceDto>, videos: JsonElement?, links: JsonElement?)`
- `ActivityTypeDto(iTiposActividadesId: Int, cTiposActividadesDsc: String?)`
- `AttendanceDayDto(dia: String?, estado: Int?)`
- `GradesResponse(box1: List<JsonObject>, box2: List<JsonObject>)`
- `CalendarRequest(iAnio: Int, iMes: Int, iPersId: Int, iControlCicloAcad: Int)`
- `CalendarActivityDto(id: Int, cActividadesTitulo: String?, cCurso: String?, cTiposActividadesDsc: String?, iTiposActividadesId: Int?, dActividadesEntrega: String?, dActividadesPublicacion: String?, cActividadesDsc: String?, cEstadoActividadEstud: String?, iCurricCursoId: Int?, hashedId: String?, iControlCicloAcad: Int?)`

### 6.3 Archivos / tareas / acciones

- `RepositoryFilesRequest(id: Int, url: String? = null)`
- `RepositoryFileDto(iArchivoId: Int, cNombre: String?, cTipo: String?, cPeso: String?, address: String?, dFechaSubida: String?, cUbicacion: String?, iCategoria: Int?, iPersId: Int?, bEstadoActivo: Int?, iProgramasAcadId: Int?, select: Boolean = true)`
- `UploadFileResponse(file: String?)`
- `TaskAttachmentsResponse(validated: Boolean, mensaje: String?, data: List<TaskAttachmentDto>, tipoTarea: JsonElement?)`
- `TaskAttachmentDto(iActividadesId: Int, iActivRptaId: Int?, iActivRptaEstadoCierre: Int?, dtActivRptaEval: String?, nActivRptaNotaEval: String?, cObservacion: String?, cActRespArchArchivo: String?, iActRespArchId: Int, cNombre: String?, address: String?, files: Int?, cNombres: String?)`
- `RespondActivityRequest(actividadId: Int, estudId: Int, persId: Int, archivo: List<RepositoryFileDto>, iGrupoId: Int = 0)`
- `UpdateTaskClosureRequest(actividadId: Int, estudId: Int, persId: Int, estadoCierre: Int, grupo: Int = 0)`
- `ApiActionResult(validated: Boolean, mensaje: String?, data: JsonElement?)`

---

## 7. Parsers de respuestas dinámicas (`SigeunParsers.kt`)

| Función | Entrada | Salida | Reglas clave |
|---|---|---|---|
| `parseParticipants(json)` | `JsonElement` | `List<Participant>` | Array directo u objeto con `data`/`estudiantes`/`alumnos`; alias de nombres/apellidos/código; id `iPersId`/`iEstudId` o índice+1; dedupe por código/id; orden por apellido y nombre. |
| `parseAttendance(courseId, items)` | `List<AttendanceDayDto>` | `AttendanceSummary` | `dia` con `parseSigeunDate`; `estado` 0-4; dedupe por fecha; orden por fecha; `buildAttendanceSummary`. |
| `parseGrades(response)` | `GradesResponse` | `List<ActivityGrade>` | `box2[0].header_X` es string JSON → array; `box1[0][activityId]` es la nota; alias de campos; ordena por unidad/semana/actividad. |
| `parseSubmission(json)` | `JsonElement` | `SubmissionFeedback` | `data` array u objeto; alias de nota/comentario/fecha; `json_archivos_respuestas` array o string JSON; alias de nombre/tamaño/url. |

---

## 8. Del DTO al modelo de la app

| DTO | Modelo de dominio | Notas |
|---|---|---|
| `CourseDto` | `Course` | `id = hashedId`, `code = cCurricCursoCod`, `period`, `participants`, `credits`, `hours`, `color`, `curricCursoId`, `rawCode`. |
| `CourseDetailDto` | `Course` | Usa fallback de caché; `iTotMatriculados` se parsea con regex; `id` = hashedId recibido. |
| `ThemeDto` + `CurrentWeekDto` | `Week` | `number = iSemSilActId.toIntOrNull() ?: 0`; fechas solo si `weekNumber == currentWeek.week`. |
| `ActivityDto` | `Activity` | `id = iActividadesId`, `weekId = iSecuActId ?: 0`, `status = mapActivityStatus(studentStatus)`, `type = mapActivityType(typeId)`, `dueDate = parseSigeunDateTime(...)`. |
| `ActivityDetailDto` | `Activity` + `ActivityDetail` | `Activity` desde la semana si existe; si no, `PENDIENTE`; `groupId = iCurricCursosDetsGrupoId`; `resources = files` o fallback. |
| `ResourceDto` | `Resource` | `id = activityResourceId ?: fileId ?: 0`, `sizeKb` coma → punto; `address` limpio. |
| `RepositoryFileDto` | `RepositoryFile` | `active = (bEstadoActivo ?: 1) == 1`; `uploadedAt` se parsea; `toDto()` invierte con `uploadDateTimeFormatter`. |
| `TaskAttachmentsResponse` | `TaskAttachments` | Filtra `attachmentId > 0`; `closureState` del primer `data`; `isClosed = closureState == 1`. |
| `ApiActionResult` | `TaskActionResult` | `validated` → `success`, `mensaje` → `message`. |
| `CalendarActivityDto` | `CalendarEvent` | Se cruza con `Course` por `hashedId`/`curricCursoId`/nombre; filtra `TAREA`/`EXAMEN`. |
| `ProfileDto` | `TokenStore` | Guarda `persId`, `estudId`, DNI, código, nombre y periodo. |

---

## 9. Notas de riesgo para agentes

1. **No hay que confundir tokens:** el **token de SIGEUN** está cifrado en `TokenStore` (Android). El **`APP_TOKEN`** de Trazo es para el servidor de informes (`https://64.23.229.136.nip.io`), no para SIGEUN. La **`AI_API_KEY`** de OpenCode vive solo en el Droplet `/opt/trazo/.env`; nunca en la app.
2. **La IA no ejecuta SIGEUN:** `server/src/ai.js` no conoce ni recibe el token de SIGEUN. Las acciones de entrega/cierre son de la app.
3. **No probar entrega en la tarea real.** Usar una tarea de prueba. En la prueba de diciembre, `respondActivity` devolvió HTTP 500 `Server Error`; el PDF quedó en Mis Recursos y no se entregó nada. Ya existen dos copias huérfanas en Mis Recursos; no se deben borrar sin autorización del estudiante.
4. **Doble envío:** la app ya tiene `sigeunActionInFlight` síncrono y checkbox en el diálogo; no quitar esa protección.
5. **Respuestas dinámicas:** `getParticipants`, `getSubmission` y `getGrados` dependen de parsers tolerantes; si SIGEUN cambia nombres de campos, actualizar los alias en `SigeunParsers.kt`.
6. **Fechas:** el formato de `dActividadesEntrega` es `yyyy-MM-dd HH:mm:ss[.SSS]`; si viene otro, `parseSigeunDateTime` devuelve `null` y la actividad queda sin fecha.
7. **`matrisNotas`** está escrito así en el backend; no “corregir” el path a `matrizNotas`.
8. **Calendar:** el endpoint devuelve un array JSON crudo; `getCalendarActivities` lo decodifica a mano.
9. **Error 429:** `execute`/`executeRaw` reintentan hasta 2 veces con backoff de 800/1600 ms; el throttle base es 350 ms.
10. **401/403:** en endpoints autenticados se traduce a `SessionExpiredException`; en login/two-factor no, para poder mostrar credenciales inválidas.
11. **`getRepositoryFiles`** tiene caché de 10 minutos y `uploadRepositoryFile` la invalida; los flujos de entrega usan `force = true`.
12. **Archivos de Mis Recursos:** no hay endpoint de borrado en `SigeunApi`; `deleteTaskFile` solo quita un adjunto de la respuesta de la tarea.

---

## 10. Referencias de archivos

- `app/src/main/java/com/example/aulavirtualr/data/remote/sigeun/SigeunApi.kt`
- `app/src/main/java/com/example/aulavirtualr/data/remote/sigeun/dto/SigeunDtos.kt`
- `app/src/main/java/com/example/aulavirtualr/data/remote/sigeun/SigeunMapper.kt`
- `app/src/main/java/com/example/aulavirtualr/data/remote/sigeun/SigeunParsers.kt`
- `app/src/main/java/com/example/aulavirtualr/data/repository/SigeunAulaRepository.kt`
- `app/src/main/java/com/example/aulavirtualr/data/repository/AulaRepository.kt`
- `app/src/main/java/com/example/aulavirtualr/data/local/TokenStore.kt`
- `app/src/main/java/com/example/aulavirtualr/data/model/Models.kt`
- `docs/HANDOFF.md`
- `server/src/ai.js` (IA de Trazo; no toca SIGEUN)
