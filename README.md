# Trazo

### Planifica, organiza y desarrolla tus trabajos académicos con apoyo de IA

Trazo es una aplicación Android que reúne la información de tu aula virtual y te acompaña desde la consigna de una tarea hasta un borrador de trabajo listo para revisar.

---

## Objetivo

Estudiar y entregar trabajos universitarios suele implicar revisar varias pantallas, fechas y recursos por separado, y luego empezar la redacción desde cero. **Trazo busca reducir esa fricción**: concentra tu información académica en un solo lugar, te ayuda a anticipar entregas y convierte una consigna en un plan de trabajo y un documento de borrador con apoyo de inteligencia artificial.

La app está pensada como un **espacio de planificación y redacción asistida**. No reemplaza la revisión del estudiante ni entrega trabajos de forma automática: el estudiante decide qué hacer con el resultado.

---

## ¿Qué hace?

### 1. Organiza tu día a día académico

- Consulta tus **cursos**, semanas y actividades del periodo.
- Revisa el **calendario** mensual con tus próximas entregas y fechas importantes.
- Accede a los **recursos** de cada actividad y a tu lista de **Mis Recursos**.
- Consulta **compañeros**, **calificaciones** y **asistencia** de tus cursos.
- Mantiene tus tareas al día y te muestra su estado de entrega.

### 2. Te ayuda a planificar

- Destaca las **próximas entregas** y las tareas pendientes.
- Organiza los planes de trabajo por tarea y por hilo del asistente.
- Permite preparar el trabajo con tiempo y guardar tus avances.

### 3. Asistente académico con IA

Por cada trabajo puedes abrir un hilo en el asistente, vincular la tarea y su consigna, y:

- Analizar la consigna para identificar requisitos y estructura.
- Recibir preguntas breves para completar el contexto del trabajo.
- Obtener un **plan de trabajo** paso a paso.
- Generar un **borrador de informe en PDF** con las secciones desarrolladas.
- **Detener** una generación en curso o **deshacer** el último mensaje.
- Conservar el historial de tus hilos, preguntas, planes y documentos.

> El PDF que produce la app es un **documento de trabajo**. El estudiante puede revisarlo, editarlo y decidir cómo continuar.

### 4. Funciona con o sin conexión

- Guarda localmente la información académica ya consultada para mostrarla de inmediato al volver a abrir la app.
- Sincroniza los cambios en segundo plano y permite actualizar manualmente deslizando hacia abajo.
- Sin conexión permite consultar los cursos, el calendario, las tareas y tus hilos; las acciones que necesitan Internet se deshabilitan con un aviso claro.
- Al volver la conexión, la información se actualiza automáticamente.

### 5. Entrega bajo tu control

- La IA **no** ejecuta entregas ni marca tareas como terminadas.
- Las acciones críticas del aula virtual requieren confirmación explícita del estudiante.
- Antes de entregar o cerrar una tarea, la app verifica el estado actualizado y evita envíos duplicados.

---

## Flujo de uso

1. **Inicia sesión** con tu cuenta del aula virtual.
2. **Explora Inicio / Aula Virtual**: cursos, próximas entregas, calendario, recursos y Mis Recursos.
3. Elige una **tarea** o crea un **hilo** en el Asistente y adjunta el proyecto.
4. Pide al asistente que **analice la consigna**; responde o salta las preguntas.
5. Pulsa **Desarrollar el informe** para generar el borrador.
6. Abre la **vista previa del PDF** y revisa el resultado.
7. Solo si tú lo decides, gestiona la entrega desde la ficha de la tarea con confirmación explícita.

---

## Tecnología

| Capa | Herramientas |
|---|---|
| Aplicación móvil | Kotlin, Jetpack Compose, Material 3, Navigation Compose |
| Persistencia local | Room / SQLite |
| Red y datos | OkHttp, Kotlinx Serialization |
| Animaciones | Lottie |
| Servicio de documentos | Node.js + LaTeX (generación y compilación de PDF) |
| Inteligencia artificial | Servicio de servidor mediante API; las credenciales nunca se incluyen en la app |

---

## Estructura del repositorio

```text
.
├── app/       Aplicación Android (Kotlin + Jetpack Compose)
├── server/    Servicio de generación de documentos y apoyo con IA
└── docs/      Documentación técnica y evidencias de pruebas
```

---

## Cómo ejecutar el proyecto

### Aplicación Android

Requisitos:

- Android Studio con soporte para la versión de Gradle del proyecto.
- JDK incluido con Android Studio (o JDK 17 o superior).
- Dispositivo físico o emulador con Android 8.0 o superior.

Pasos:

1. Abre la carpeta del repositorio en Android Studio.
2. Espera a que Gradle sincronice las dependencias.
3. Conecta un dispositivo con depuración USB o inicia un emulador.
4. Ejecuta la configuración de la app o compila desde consola:

```powershell
.\gradlew.bat assembleDebug
```

El APK de depuración se genera en la carpeta de salida del módulo `app`.

### Servicio de documentos

El servicio incluido en `server/` requiere Node.js 20 o superior y una distribución de LaTeX con `latexmk`. Las credenciales y la configuración del servicio se definen mediante variables de entorno locales; no se publican en el repositorio. Revisa `server/README.md` para el detalle de ejecución y las variables necesarias.

---

## Privacidad y uso responsable

- Las credenciales de acceso del aula virtual se almacenan de forma cifrada en el dispositivo.
- La clave del servicio de inteligencia artificial permanece únicamente en el servidor y nunca se incluye en la aplicación.
- El repositorio no contiene credenciales, claves ni datos personales reales de estudiantes.
- La información académica se conserva para permitir el uso sin conexión y se separa por cuenta y periodo.
- Trazo se ofrece como apoyo para planificar y redactar un borrador. La revisión final, las decisiones académicas y la entrega son responsabilidad del estudiante.

---

## Estado del proyecto

Proyecto académico en evolución. Las líneas previstas incluyen ampliar la lectura de fuentes y archivos, enriquecer los documentos generados (tablas, imágenes y diagramas), añadir iteración asistida sobre el borrador y más formatos de exportación.

---

<div align="center">

**Trazo** · Planificación académica asistida para estudiantes.

</div>
