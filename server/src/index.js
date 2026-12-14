import 'dotenv/config';
import Fastify from 'fastify';
import fastifyStatic from '@fastify/static';
import { randomUUID } from 'node:crypto';
import fs from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { compileReport } from './latex.js';
import { sampleSpec, specSchema } from './spec.js';
import {
  draftRequestSchema,
  outlineRequestSchema,
  runDraft,
  runOutline
} from './ai.js';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(__dirname, '..');
const WORK_DIR = path.join(ROOT, 'work');
const OUTBOX_DIR = path.join(ROOT, 'outbox');
const PORT = Number(process.env.PORT || 8787);
const APP_TOKEN = process.env.APP_TOKEN || '';

await fs.mkdir(WORK_DIR, { recursive: true });
await fs.mkdir(OUTBOX_DIR, { recursive: true });

const app = Fastify({
  logger: {
    level: process.env.LOG_LEVEL || 'info'
  },
  bodyLimit: 2 * 1024 * 1024
});

app.register(fastifyStatic, {
  root: OUTBOX_DIR,
  prefix: '/files/',
  decorateReply: false
});

app.addHook('onRequest', async (request, reply) => {
  if (request.url === '/health') return;
  const authorization = request.headers.authorization || '';
  if (!APP_TOKEN || authorization !== `Bearer ${APP_TOKEN}`) {
    return reply.code(401).send({ error: 'unauthorized' });
  }
});

const rateHits = new Map();
const aiHits = new Map();
const AI_DAILY_LIMIT = Number(process.env.AI_DAILY_LIMIT || 20);

function allowRequest(key, limit) {
  const now = Date.now();
  const entry = rateHits.get(key) || { start: now, count: 0 };
  if (now - entry.start > 60_000) {
    entry.start = now;
    entry.count = 0;
  }
  entry.count += 1;
  rateHits.set(key, entry);
  return entry.count <= limit;
}

function allowAiCall() {
  const today = new Date().toISOString().slice(0, 10);
  const used = aiHits.get(today) || 0;
  if (used >= AI_DAILY_LIMIT) return false;
  aiHits.set(today, used + 1);
  return true;
}

app.get('/health', async () => ({
  ok: true,
  service: 'trazo-server',
  version: '0.1.0',
  time: new Date().toISOString()
}));

app.get('/v1/sample', async () => sampleSpec);

app.post('/v1/compile', async (request, reply) => {
  if (!allowRequest(`compile:${request.ip}`, 10)) {
    return reply.code(429).send({
      error: 'rate_limited',
      message: 'Demasiadas compilaciones. Intenta en un minuto.'
    });
  }

  const parsed = specSchema.safeParse(request.body);
  if (!parsed.success) {
    return reply.code(400).send({
      error: 'invalid_spec',
      message: 'La ficha no es válida.',
      details: parsed.error.flatten()
    });
  }

  const id = randomUUID();
  const workDir = path.join(WORK_DIR, id);
  const outPdf = path.join(OUTBOX_DIR, `${id}.pdf`);

  try {
    const result = await compileReport({
      spec: parsed.data,
      workDir,
      outPdf
    });
    return reply.send({ id, ...result });
  } catch (error) {
    request.log.error({ err: error }, 'compile_failed');
    return reply.code(422).send({
      error: 'compile_failed',
      message: error.message || 'No se pudo compilar el documento.',
      log: error.logTail || ''
    });
  }
});

function aiErrorStatus(error) {
  if (error.code === 'ai_not_configured') return 503;
  if (error.code === 'ai_daily_limit') return 429;
  if (error.status === 504) return 504;
  return 502;
}

app.post('/v1/outline', async (request, reply) => {
  if (!allowRequest(`outline:${request.ip}`, 10)) {
    return reply.code(429).send({
      error: 'rate_limited',
      message: 'Demasiadas solicitudes. Intenta en un minuto.'
    });
  }

  const parsed = outlineRequestSchema.safeParse(request.body);
  if (!parsed.success) {
    return reply.code(400).send({
      error: 'invalid_request',
      message: 'La tarea no es válida.',
      details: parsed.error.flatten()
    });
  }

  try {
    const result = await runOutline(parsed.data, { aiLimit: allowAiCall });
    return reply.send(result);
  } catch (error) {
    request.log.error({ err: error }, 'outline_failed');
    return reply.code(aiErrorStatus(error)).send({
      error:
        error.code ||
        (error.name === 'ZodError' ? 'invalid_ai_response' : 'ai_failed'),
      message:
        error.name === 'ZodError'
          ? 'La IA devolvió un formato inválido. Intenta de nuevo.'
          : error.message || 'No se pudo generar la estructura.'
    });
  }
});

app.post('/v1/draft', async (request, reply) => {
  if (!allowRequest(`draft:${request.ip}`, 10)) {
    return reply.code(429).send({
      error: 'rate_limited',
      message: 'Demasiadas solicitudes. Intenta en un minuto.'
    });
  }

  const parsed = draftRequestSchema.safeParse(request.body);
  if (!parsed.success) {
    return reply.code(400).send({
      error: 'invalid_request',
      message: 'La ficha no es válida.',
      details: parsed.error.flatten()
    });
  }

  try {
    const result = await runDraft(parsed.data, { aiLimit: allowAiCall });
    return reply.send(result);
  } catch (error) {
    request.log.error({ err: error }, 'draft_failed');
    return reply.code(aiErrorStatus(error)).send({
      error:
        error.code ||
        (error.name === 'ZodError' ? 'invalid_ai_response' : 'ai_failed'),
      message:
        error.name === 'ZodError'
          ? 'La IA devolvió un formato inválido. Intenta de nuevo.'
          : error.message || 'No se pudo redactar el documento.'
    });
  }
});

setInterval(async () => {
  const maxAge = 60 * 60 * 1000;
  const now = Date.now();
  for (const directory of [WORK_DIR, OUTBOX_DIR]) {
    const entries = await fs.readdir(directory).catch(() => []);
    for (const entry of entries) {
      const target = path.join(directory, entry);
      const stat = await fs.stat(target).catch(() => null);
      if (stat && now - stat.mtimeMs > maxAge) {
        await fs.rm(target, { recursive: true, force: true }).catch(() => {});
      }
    }
  }
}, 10 * 60 * 1000).unref();

try {
  await app.listen({ host: '127.0.0.1', port: PORT });
  app.log.info(`trazo-server escuchando en 127.0.0.1:${PORT}`);
} catch (error) {
  app.log.error(error);
  process.exit(1);
}
