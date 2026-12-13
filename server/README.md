# Trazo report server

Servidor Node que convierte una ficha estructurada en un PDF usando las
plantillas LaTeX del proyecto. En esta fase **no llama a la IA**: solo valida
el flujo de compilación.

## Requisitos

- Node 20 o superior.
- `latexmk` y una distribución LaTeX (MiKTeX en Windows, TeX Live en Linux).

## Ejecutar en local

```powershell
cd server
npm install
Copy-Item .env.example .env
# edita .env y pon un APP_TOKEN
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

La respuesta trae `{ id, pdfUrl, pdfBytes }`. Descarga:

```powershell
curl -H "Authorization: Bearer TU_TOKEN" `
  http://127.0.0.1:8787/files/ID.pdf -o salida.pdf
```

## Despliegue en Ubuntu 24.04

```bash
sudo apt update
sudo apt install -y latexmk texlive-latex-base texlive-latex-recommended \
  texlive-latex-extra texlive-lang-spanish texlive-fonts-recommended
curl -fsSL https://deb.nodesource.com/setup_22.x | sudo -E bash -
sudo apt install -y nodejs
sudo useradd -m -s /bin/bash trazo
sudo mkdir -p /opt/trazo
sudo cp -r . /opt/trazo
sudo chown -R trazo:trazo /opt/trazo
```

Copia `.env.example` a `.env`, define `APP_TOKEN` y los datos de IA cuando
corresponda. Luego:

```bash
sudo cp trazo.service /etc/systemd/system/trazo.service
sudo systemctl daemon-reload
sudo systemctl enable --now trazo
sudo systemctl status trazo
```

Caddy:

```bash
sudo cp Caddyfile /etc/caddy/Caddyfile
sudo systemctl reload caddy
```

La URL será `https://<ip>.nip.io`. Firewall:

```bash
sudo ufw allow OpenSSH
sudo ufw allow 80
sudo ufw allow 443
sudo ufw --force enable
```

## Notas

- El servidor escucha en `127.0.0.1:8787`; Caddy lo publica con HTTPS.
- No recibe el token de SIGEUN. La app hace las acciones de SIGEUN.
- Los archivos de `work/` y `outbox/` se limpian después de una hora.
- La IA (`/v1/outline` y `/v1/draft`) queda pendiente para la siguiente fase.
