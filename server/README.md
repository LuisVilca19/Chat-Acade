# Trazo — Servicio de documentos

Componente del servidor de **Trazo** que convierte la ficha de un trabajo académico en un **documento de borrador en PDF** compilado con LaTeX. Opcionalmente se apoya en un modelo de inteligencia artificial para analizar la consigna y redactar las secciones del documento.

## Objetivo

Ofrecer a la aplicación Android un servicio propio para:

1. Analizar la consigna de una tarea y proponer una estructura de trabajo.
2. Redactar un borrador a partir de la información que el estudiante proporciona.
3. Compilar ese borrador con plantillas LaTeX y devolver el PDF listo para revisar.

El resultado es un **documento de trabajo**: el estudiante lo revisa, lo ajusta y decide cómo continuar.

## Alcance

- El servicio **no** se conecta al aula virtual ni conoce las credenciales del estudiante.
- **No** realiza entregas, cierres de tareas ni ninguna acción dentro del aula virtual; esas acciones las controla la aplicación con confirmación del estudiante.
- Las credenciales del proveedor de IA permanecen únicamente en el servidor y nunca se incluyen en la aplicación móvil.
- No almacena datos personales de estudiantes; los archivos temporales generados durante la compilación se eliminan pasados unos minutos.

## Tecnología

- Node.js 20 o superior.
- LaTeX (`latexmk` y una distribución como TeX Live o MiKTeX) para la compilación del PDF.
- Plantillas LaTeX en `templates/` con variantes de presentación.

## Configuración

El servicio se configura mediante variables de entorno en un archivo `.env` local, tomando como referencia `.env.example`:

- Puerto de escucha del servicio.
- Token de acceso utilizado por la aplicación.
- Proveedor, modelo y clave de IA (opcionales según el modo de uso).

No se deben publicar credenciales reales ni archivos `.env` en el repositorio.

## Ejecución local

```bash
cd server
npm install
npm start
```

El servicio expone una API HTTP autenticada mediante token. La lógica de las rutas, la integración con IA y la compilación de documentos se encuentra en `src/`.

## Estructura

```text
server/
├── src/        Lógica del servicio, integración con IA y compilación LaTeX
├── templates/  Plantillas LaTeX y recursos de imagen
├── .env.example
└── package.json
```

## Estado

Componente en evolución dentro de un proyecto académico. Funcionalidad actual: generación de borradores en PDF a partir de una ficha de trabajo. Líneas futuras: mayor riqueza en el documento (tablas, figuras y diagramas), iteración asistida sobre el borrador y nuevos formatos de exportación.
