import { createHash } from 'node:crypto';
import { z } from 'zod';

const taskSchema = z.object({
  course: z.string().max(120).default(''),
  title: z.string().min(1).max(200),
  dueDate: z.string().max(40).default(''),
  description: z.string().max(20000).default(''),
  rubric: z.string().max(20000).default(''),
  sources: z.array(z.string().max(200)).max(20).default([])
});

export const outlineRequestSchema = z.object({
  sessionId: z.string().max(120).optional(),
  task: taskSchema,
  notes: z.string().max(4000).default(''),
  template: z.enum(['formal', 'casual']).default('formal')
});

const outlineResponseSchema = z.object({
  summary: z.string().min(1).max(1500),
  title: z.string().min(1).max(200),
  subtitle: z.string().max(200).default(''),
  workType: z.string().max(120).default('Informe técnico'),
  designBase: z.preprocess((value) => String(value ?? '').toLowerCase(), z.enum(['formal', 'casual'])).default('formal'),
  requiresSources: z.boolean().default(true),
  length: z.preprocess((value) => String(value ?? '').toLowerCase(), z.enum(['corta', 'media', 'larga'])).default('media'),
  tone: z.preprocess((value) => String(value ?? '').toLowerCase(), z.enum(['formal', 'casual'])).default('formal'),
  sections: z
    .array(
      z.union([
        z.string().min(1).max(160),
        z.object({ title: z.string().min(1).max(160) })
      ])
    )
    .min(3)
    .max(10)
    .transform((items) =>
      items.map((item) => (typeof item === 'string' ? item : item.title))
    ),
  requirements: z.array(z.string().max(400)).max(20).default([]),
  risks: z.array(z.string().max(400)).max(20).default([]),
  questions: z.array(z.string().max(400)).max(20).default([])
});

const draftSpecSchema = z.object({
  title: z.string().min(1).max(200),
  subtitle: z.string().max(200).default(''),
  workType: z.string().max(120).default('Informe técnico'),
  course: z.string().max(120).default(''),
  teacher: z.string().max(160).default(''),
  students: z.string().max(200).default(''),
  period: z.string().max(40).default(''),
  place: z.string().max(120).default(''),
  date: z.string().max(40).default(''),
  sections: z.array(z.string().min(1).max(160)).min(1).max(12),
  requiresSources: z.boolean().default(true),
  length: z.enum(['corta', 'media', 'larga']).default('media'),
  tone: z.enum(['formal', 'casual']).default('formal'),
  template: z.enum(['formal', 'casual']).default('formal')
});

export const draftRequestSchema = z.object({
  sessionId: z.string().max(120).optional(),
  task: taskSchema,
  spec: draftSpecSchema,
  sources: z
    .array(
      z.object({
        name: z.string().max(200),
        text: z.string().max(20000)
      })
    )
    .max(10)
    .default([]),
  notes: z.string().max(4000).default('')
});

const draftResponseSchema = z.object({
  sections: z
    .array(
      z.object({
        title: z.string().min(1).max(160),
        content: z.string().min(1).max(20000)
      })
    )
    .min(1)
    .max(12)
});

const cache = new Map();
const CACHE_TTL_MS = 60 * 60 * 1000;

function config() {
  const baseUrl = (process.env.AI_BASE_URL || '').replace(/\/+$/, '');
  const apiKey = process.env.AI_API_KEY || '';
  const model = process.env.AI_MODEL || 'deepseek-v4.1-flash';
  if (!baseUrl || !apiKey) {
    const error = new Error('La IA no está configurada en el servidor.');
    error.code = 'ai_not_configured';
    throw error;
  }
  return { baseUrl, apiKey, model };
}

function sessionFor(request, fallback) {
  if (request.sessionId) return request.sessionId;
  return `trazo-${createHash('sha256').update(fallback).digest('hex').slice(0, 16)}`;
}

function stripHtml(value) {
  return String(value || '')
    .replace(/<br\s*\/?>/gi, '\n')
    .replace(/<\/(p|div|li)>/gi, '\n')
    .replace(/<[^>]+>/g, '')
    .replace(/\n{3,}/g, '\n\n')
    .trim();
}

function extractJson(value) {
  const text = String(value || '').trim();
  const fenced = text.match(/```(?:json)?\s*([\s\S]*?)```/i);
  const raw = fenced ? fenced[1] : text;
  const start = raw.indexOf('{');
  const end = raw.lastIndexOf('}');
  if (start >= 0 && end > start) return raw.slice(start, end + 1);
  return raw;
}

async function callModel({ system, user, maxTokens, sessionId }) {
  const { baseUrl, apiKey, model } = config();
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 150_000);

  try {
    const response = await fetch(`${baseUrl}/chat/completions`, {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${apiKey}`,
        'Content-Type': 'application/json',
        'User-Agent': 'trazo-server/0.1',
        'x-opencode-session': sessionId
      },
      body: JSON.stringify({
        model,
        messages: [
          { role: 'system', content: system },
          { role: 'user', content: user }
        ],
        temperature: 0.2,
        max_tokens: maxTokens
      }),
      signal: controller.signal
    });

    const raw = await response.text();
    let payload;
    try {
      payload = JSON.parse(raw);
    } catch {
      payload = null;
    }

    if (!response.ok) {
      const message =
        payload?.error?.message || payload?.message || `Error del proveedor (${response.status}).`;
      const error = new Error(message);
      error.status = response.status;
      throw error;
    }

    const choice = payload?.choices?.[0];
    const content = choice?.message?.content;
    if (!content || !String(content).trim()) {
      throw new Error('El modelo no devolvió contenido útil. Intenta de nuevo.');
    }

    const usage = payload?.usage || {};
    let parsedData;
    try {
      parsedData = JSON.parse(extractJson(content));
    } catch {
      const invalid = new Error(
        'La IA devolvió una respuesta incompleta. Intenta de nuevo.'
      );
      invalid.code = 'invalid_ai_response';
      throw invalid;
    }

    return {
      data: parsedData,
      usage: {
        inputTokens: usage.prompt_tokens ?? 0,
        outputTokens: usage.completion_tokens ?? 0,
        totalTokens: usage.total_tokens ?? 0,
        cost: usage.cost ?? 0,
        allowance: usage.opencode?.allowance ?? 0
      }
    };
  } catch (error) {
    if (error.name === 'AbortError') {
      const timeout = new Error('La IA tardó demasiado en responder.');
      timeout.status = 504;
      throw timeout;
    }
    throw error;
  } finally {
    clearTimeout(timer);
  }
}

const systemPrompt =
  'Eres un asistente académico para estudiantes universitarios. ' +
  'No inventes datos, fechas, normas ni citas. Si falta información, indícalo. ' +
  'Respondes únicamente con un objeto JSON válido, sin markdown ni texto adicional.';

export async function runOutline(request, { aiLimit }) {
  const cacheKey = createHash('sha256')
    .update(JSON.stringify({ type: 'outline-v2', request }))
    .digest('hex');
  const cached = cache.get(cacheKey);
  if (cached && cached.expiresAt > Date.now()) {
    return { ...cached.value, cached: true };
  }

  if (!aiLimit()) {
    const error = new Error('Límite diario de IA alcanzado.');
    error.code = 'ai_daily_limit';
    throw error;
  }

  const sessionId = sessionFor(request, request.task.title);
  const task = request.task;
  const userPrompt = `
Analiza la consigna y propón la estructura de un trabajo académico.

Devuelve SOLO este objeto JSON:
{
  "summary": "resumen breve de lo que se va a elaborar",
  "title": "título del trabajo",
  "subtitle": "subtítulo breve",
  "workType": "Informe técnico | Ensayo | Laboratorio | Presentación",
  "designBase": "formal" | "casual",
  "requiresSources": true | false,
  "length": "corta" | "media" | "larga",
  "tone": "formal" | "casual",
  "sections": ["título de sección", "..."],
  "requirements": ["requisito concreto", "..."],
  "risks": ["riesgo o error común", "..."],
  "questions": ["pregunta útil para el estudiante", "..."]
}

Reglas:
- Entre 4 y 8 secciones. Conserva los títulos exigidos por el docente.
- Ordena los requisitos explícitos por dependencia. Usa acciones concretas y conserva cantidades y formatos.
- En summary indica el primer paso realizable, qué evidencia producir y cómo revisarla.
- Si hay avances o cambios en las notas, adapta el siguiente paso. Distingue sugerencias de obligaciones.
- Pregunta al estudiante solo por decisiones que cambien el plan y que no estén respondidas.
- No inventes requisitos que no estén en la consigna.
- Si la consigna no menciona rúbrica, no la inventes.
- Usa español.

Datos de la tarea:
- Curso: ${task.course || 'sin curso'}
- Título: ${task.title}
- Fecha de entrega: ${task.dueDate || 'sin fecha'}
- Plantilla base: ${request.template}

Consigna:
${stripHtml(task.description) || '(sin descripción)'}

Rúbrica:
${stripHtml(task.rubric) || '(sin rúbrica)'}

Fuentes mencionadas:
${(task.sources || []).join(', ') || '(ninguna)'}

Notas del usuario:
${request.notes || '(ninguna)'}
`;

  const result = await callModel({
    system: systemPrompt,
    user: userPrompt,
    maxTokens: 3000,
    sessionId
  });

  const parsed = outlineResponseSchema.parse(result.data);
  const value = { ...parsed, usage: result.usage };
  cache.set(cacheKey, { value, expiresAt: Date.now() + CACHE_TTL_MS });
  return value;
}

export async function runDraft(request, { aiLimit }) {
  const cacheKey = createHash('sha256')
    .update(JSON.stringify({ type: 'draft', request }))
    .digest('hex');
  const cached = cache.get(cacheKey);
  if (cached && cached.expiresAt > Date.now()) {
    return { ...cached.value, cached: true };
  }

  if (!aiLimit()) {
    const error = new Error('Límite diario de IA alcanzado.');
    error.code = 'ai_daily_limit';
    throw error;
  }

  const sessionId = sessionFor(request, request.spec.title);
  const { spec, task } = request;
  const sourcesText = request.sources
    .map((source) => `### ${source.name}\n${source.text}`)
    .join('\n\n')
    .slice(0, 24000);

  const userPrompt = `
Redacta el contenido de cada sección del trabajo en Markdown básico.
Usa párrafos y listas cuando aporten claridad. No inventes citas ni datos.
Si usas una fuente, menciona su nombre entre paréntesis.
Extensión: ${spec.length} (máximo 1200 caracteres por sección). Tono: ${spec.tone}.

Devuelve SOLO este objeto JSON:
{
  "sections": [
    { "title": "título exacto de la sección", "content": "contenido en Markdown" }
  ]
}

Ficha:
- Título: ${spec.title}
- Subtítulo: ${spec.subtitle}
- Tipo: ${spec.workType}
- Curso: ${spec.course}
- Docente: ${spec.teacher}
- Estudiante(s): ${spec.students}
- Periodo: ${spec.period}
- Fecha: ${spec.date}
- ¿Requiere fuentes?: ${spec.requiresSources ? 'sí' : 'no'}
- Plantilla: ${spec.template}

Secciones pedidas (en este orden):
${spec.sections.map((section, index) => `${index + 1}. ${section}`).join('\n')}

Consigna:
${stripHtml(task.description) || '(sin descripción)'}

Rúbrica:
${stripHtml(task.rubric) || '(sin rúbrica)'}

Fuentes disponibles:
${sourcesText || '(ninguna)'}

Notas del usuario:
${request.notes || '(ninguna)'}
`;

  const result = await callModel({
    system: systemPrompt,
    user: userPrompt,
    maxTokens: 9000,
    sessionId
  });

  const parsed = draftResponseSchema.parse(result.data);
  const value = { ...parsed, usage: result.usage };
  cache.set(cacheKey, { value, expiresAt: Date.now() + CACHE_TTL_MS });
  return value;
}
