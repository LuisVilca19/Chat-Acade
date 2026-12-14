# Trazo report server

Servidor Node que convierte una ficha académica en un PDF usando las plantillas
LaTeX del proyecto. Incluye generación de estructura y redacción con IA.

## Endpoints

| Método | Ruta | Función |
|---|---|---|
| GET | `/health` | Estado público |
| GET | `/v1/sample` | Ficha de ejemplo |
| POST | `/v1/outline` | Analiza la consigna y propone estructura |
| POST | `/v1/draft` | Redacta las secciones en Markdown |
| POST | `/v1/compile` | Copia la plantilla, escribe secciones y compila |
| GET | `/files/:id.pdf` | Descarga el PDF generado |

Todos los endpoints salvo `/health` requieren:

```http
Authorization: Bearer <APP_TOKEN>
```

## Variables de entorno

```env
PORT=8787
APP_TOKEN=token-largo-de-la-app
AI_BASE_URL=https://opencode.ai/inference/go/openai/v1
AI_API_KEY=...
AI_MODEL=deepseek-v4.1-flash
AI_DAILY_LIMIT=20
```

- `APP_TOKEN` es el token de la app, **no** la key del modelo.
- La key de IA se queda en el servidor; nunca va al APK ni al repositorio.
- `AI_DAILY_LIMIT` limita las llamadas de IA por día.

## Requisitos

- Node 20 o superior.
- `latexmk` y una distribución LaTeX (MiKTeX en Windows, TeX Live en Linux).
- Para Ubuntu: `lmodern`, `texlive-latex-extra`, `texlive-lang-spanish`.

## Ejecutar en local

```powershell
cd server
npm install
Copy-Item .env.example .env
# edita .env
npm start
```

Pruebas:

```powershell
curl http://127.0.0.1:8787/health
curl -H "Authorization: Bearer TU_TOKEN" http://127.0.0.1:8787/v1/sample
```

Compilar el ejemplo:

```powershell
$body = curl -H "Authorization: Bearer TU_TOKEN" http://127.0.0.1:8787/v1/sample
curl -X POST http://127.0.0.1:8787/v1/compile `
  -H "Authorization: Bearer TU_TOKEN" `
  -H "Content-Type: application/json" `
  -d $body
```

## Flujo de IA

1. `POST /v1/outline` recibe la tarea y devuelve un JSON con título,
   subtítulo, secciones, requisitos, riesgos y preguntas.
2. La app muestra la respuesta y actualiza la ficha.
3. `POST /v1/draft` recibe la ficha y las fuentes, y devuelve las secciones
   redactadas en Markdown.
4. `POST /v1/compile` recibe la ficha con las secciones y genera el PDF.
5. La app descarga el PDF y lo adjunta a la tarea con confirmación del usuario.

La IA **no** tiene acceso a SIGEUN: solo redacta; la app hace las acciones.

## Despliegue en Ubuntu 24.04

```bash
sudo apt update
sudo apt install -y latexmk lmodern texlive-latex-base \
  texlive-latex-recommended texlive-latex-extra \
  texlive-lang-spanish texlive-fonts-recommended
curl -fsSL https://deb.nodesource.com/setup_22.x | sudo -E bash -
sudo apt install -y nodejs
sudo useradd -m -s /bin/bash trazo
sudo mkdir -p /opt/trazo
sudo cp -r . /opt/trazo
sudo chown -R trazo:trazo /opt/trazo
```

Luego:

```bash
sudo cp trazo.service /etc/systemd/system/trazo.service
sudo systemctl daemon-reload
sudo systemctl enable --now trazo
sudo cp Caddyfile /etc/caddy/Caddyfile
sudo systemctl reload caddy
sudo ufw allow OpenSSH
sudo ufw allow 80
sudo ufw allow 443
sudo ufw --force enable
```

## Notas

- El servidor escucha en `127.0.0.1:8787`; Caddy lo publica con HTTPS.
- Los archivos de `work/` y `outbox/` se limpian después de una hora.
- La caché de IA es en memoria y dura una hora; se pierde al reiniciar.
- El límite diario de IA protege el plan de OpenCode Go.
- DOCX y PPTX quedan fuera de esta versión; el PDF está completo.
