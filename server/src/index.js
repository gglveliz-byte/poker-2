import 'dotenv/config';
import express from 'express';
import fs from 'node:fs';

const PORT = Number(process.env.PORT || 3000);
const APP_TOKEN = (process.env.APP_TOKEN || '').trim();
const GEMINI_API_KEY = (process.env.GEMINI_API_KEY || '').trim();
const OPENAI_API_KEY = (process.env.OPENAI_API_KEY || '').trim();
const GEMINI_MODEL = (process.env.GEMINI_MODEL || 'gemini-4-hydrogen').trim();
const OPENAI_MODEL = (process.env.OPENAI_MODEL || 'gpt-6-luna').trim();
const TIMEOUT_MS = Number(process.env.TIMEOUT_MS || 25000);

const DEFAULT_PROMPT = `Eres un experto en póker (Texas Hold'em y variantes). Analiza la captura de la mesa y recomienda la mejor jugada ahora.
Ten en cuenta tu mano, las cartas comunitarias, el bote, tu stack, tu posición y las acciones disponibles.
Responde en español, máximo 12 palabras, sin explicaciones.
action: la jugada concreta, por ejemplo "Fold", "Check", "Call", "Apuesta 2bb" o "Subir a 3bb".
isPoker: true solo si la imagen muestra una mesa de póker en curso.`;

const PROMPT = (process.env.PROMPT || DEFAULT_PROMPT).trim();

const MOVE_SCHEMA = {
  type: 'object',
  properties: {
    isPoker: {
      type: 'boolean',
      description: 'true solo si la imagen muestra una mesa de póker en curso.',
    },
    action: {
      type: 'string',
      description: 'Jugada concreta: Fold, Check, Call, Bet o Raise con cantidad. Máximo 8 palabras.',
    },
  },
  required: ['isPoker', 'action'],
};

const OPENAI_SCHEMA = { ...MOVE_SCHEMA, additionalProperties: false };

const app = express();
app.set('trust proxy', 1);
app.use((req, res, next) => {
  const started = Date.now();
  res.on('finish', () => {
    const stamp = new Date().toISOString().slice(11, 19);
    console.log(`[req ${stamp}] ${clientIp(req)} ${req.method} ${req.path} ${res.statusCode} ${Date.now() - started}ms`);
  });
  next();
});
app.use(express.json({ limit: '2mb' }));

const hits = new Map();
const WINDOW_MS = 60_000;
const MAX_HITS = 30;

function clientIp(req) {
  return (req.headers['x-forwarded-for'] || '').toString().split(',')[0].trim()
    || req.socket.remoteAddress
    || 'unknown';
}

function limited(ip) {
  const now = Date.now();
  const list = (hits.get(ip) || []).filter((t) => now - t < WINDOW_MS);
  if (list.length >= MAX_HITS) {
    hits.set(ip, list);
    return true;
  }
  list.push(now);
  hits.set(ip, list);
  if (hits.size > 1000) {
    for (const [key, value] of hits) {
      if (!value.some((t) => now - t < WINDOW_MS)) hits.delete(key);
    }
  }
  return false;
}

function httpError(status, message) {
  const error = new Error(message);
  error.status = status;
  return error;
}

async function withTimeout(run) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), TIMEOUT_MS);
  try {
    return await run(controller.signal);
  } catch (error) {
    if (error.name === 'AbortError') throw httpError(504, 'provider_timeout');
    throw error;
  } finally {
    clearTimeout(timer);
  }
}

async function fetchStream(url, options) {
  return withTimeout(async (signal) => {
    const response = await fetch(url, { ...options, signal });
    if (!response.ok) {
      const detail = await response.text().catch(() => '');
      throw httpError(502, `provider_${response.status}: ${detail.slice(0, 300)}`);
    }
    return readStream(response);
  });
}

async function readStream(response) {
  if (!response.body) throw httpError(502, 'empty_stream');
  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let buffer = '';
  let text = '';
  let done = false;

  while (!done) {
    const { value, done: end } = await reader.read();
    if (end) break;
    buffer += decoder.decode(value, { stream: true });

    let index;
    while ((index = buffer.indexOf('\n')) >= 0) {
      const line = buffer.slice(0, index).replace(/\r$/, '');
      buffer = buffer.slice(index + 1);
      if (!line.startsWith('data:')) continue;
      const data = line.slice(5).trim();
      if (!data || data === '[DONE]') continue;

      let event;
      try {
        event = JSON.parse(data);
      } catch {
        continue;
      }

      const type = event.event_type || event.type;
      if (type === 'step.delta' || type === 'content.delta') {
        const delta = event.delta;
        if (delta && delta.type === 'text' && typeof delta.text === 'string') text += delta.text;
      } else if (type === 'response.output_text.delta') {
        if (typeof event.delta === 'string') text += event.delta;
      } else if (
        type === 'interaction.completed'
        || type === 'response.completed'
        || type === 'response.output_text.done'
      ) {
        done = true;
        break;
      } else if (
        type === 'error'
        || type === 'interaction.failed'
        || type === 'response.failed'
        || type === 'response.incomplete'
      ) {
        throw httpError(502, `stream_${type}`);
      }

      if (text.length > 800) throw httpError(502, 'output_too_long');
    }
  }

  return text;
}

async function askGemini(image, reasoning) {
  if (!GEMINI_API_KEY) throw httpError(503, 'gemini_not_configured');
  const body = {
    model: GEMINI_MODEL,
    system_instruction: PROMPT,
    input: [
      {
        type: 'text',
        text: 'Analiza esta captura de una mesa de póker y responde SOLO con la mejor jugada, en el formato indicado.',
      },
      { type: 'image', mime_type: 'image/jpeg', data: image },
    ],
    generation_config: { thinking_level: reasoning },
    response_format: {
      type: 'text',
      mime_type: 'application/json',
      schema: MOVE_SCHEMA,
    },
    stream: true,
    store: false,
  };
  return fetchStream(
    'https://generativelanguage.googleapis.com/v1beta/interactions',
    {
      method: 'POST',
      headers: {
        'x-goog-api-key': GEMINI_API_KEY,
        'Api-Revision': '2026-05-20',
        Accept: 'text/event-stream',
        'Content-Type': 'application/json',
      },
      body: JSON.stringify(body),
    },
  );
}

async function askOpenAi(image, reasoning) {
  if (!OPENAI_API_KEY) throw httpError(503, 'openai_not_configured');
  const body = {
    model: OPENAI_MODEL,
    instructions: PROMPT,
    input: [{
      role: 'user',
      content: [
        {
          type: 'input_text',
          text: 'Analiza esta captura de una mesa de póker y responde SOLO con la mejor jugada, en el formato indicado.',
        },
        {
          type: 'input_image',
          image_url: `data:image/jpeg;base64,${image}`,
        },
      ],
    }],
    reasoning: { effort: reasoning === 'low' ? 'none' : reasoning },
    text: {
      format: {
        type: 'json_schema',
        name: 'pokescan_move',
        strict: true,
        schema: OPENAI_SCHEMA,
      },
    },
    stream: true,
    store: false,
  };
  return fetchStream('https://api.openai.com/v1/responses', {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${OPENAI_API_KEY}`,
      Accept: 'text/event-stream',
      'Content-Type': 'application/json',
    },
    body: JSON.stringify(body),
  });
}

function cleanField(value, maxWords) {
  const text = String(value || '')
    .replace(/[→\r\n]+/g, ' ')
    .replace(/[*`#"]/g, '')
    .replace(/\s+/g, ' ')
    .trim();
  return text.split(' ').slice(0, maxWords).join(' ');
}

function validMove(move) {
  return Boolean(move)
    && move.split(/\s+/).length <= 12
    && !/[*`#\r\n]/.test(move);
}

function parseMove(raw) {
  const text = String(raw || '')
    .replace(/^```(?:json)?/i, '')
    .replace(/```$/i, '')
    .trim();

  let data = null;
  try {
    data = JSON.parse(text);
  } catch {
    const start = text.indexOf('{');
    const end = text.lastIndexOf('}');
    if (start >= 0 && end > start) {
      try {
        data = JSON.parse(text.slice(start, end + 1));
      } catch {
        return null;
      }
    }
  }
  if (!data || typeof data !== 'object') return null;
  if (data.isPoker === false) return { notTable: true };

  const action = cleanField(data.action, 8);
  if (!action) return null;

  return validMove(action) ? { move: action } : null;
}

app.get('/', (req, res) => {
  res.json({ ok: true, service: 'pokerscan-ai-server' });
});

app.get('/health', (req, res) => {
  res.json({
    ok: true,
    gemini: Boolean(GEMINI_API_KEY),
    openai: Boolean(OPENAI_API_KEY),
    geminiModel: GEMINI_MODEL,
    openaiModel: OPENAI_MODEL,
  });
});

app.post('/v1/advice', async (req, res) => {
  if (APP_TOKEN && req.get('x-app-token') !== APP_TOKEN) {
    return res.status(401).json({ error: 'unauthorized' });
  }
  if (limited(clientIp(req))) {
    return res.status(429).json({ error: 'rate_limited' });
  }

  const { provider, reasoning, image } = req.body || {};
  if (!['gemini', 'openai'].includes(provider)) {
    return res.status(400).json({ error: 'invalid_provider' });
  }
  if (!['low', 'medium', 'high'].includes(reasoning)) {
    return res.status(400).json({ error: 'invalid_reasoning' });
  }
  if (typeof image !== 'string' || image.length < 100 || image.length > 560_000) {
    return res.status(400).json({ error: 'invalid_image' });
  }

  try {
    fs.writeFileSync('last-capture.jpg', Buffer.from(image, 'base64'));
  } catch (error) {
    console.error('[capture] no se pudo guardar:', error.message);
  }

  const started = Date.now();
  try {
    const raw = provider === 'gemini'
      ? await askGemini(image, reasoning)
      : await askOpenAi(image, reasoning);
    const parsed = parseMove(raw);
    if (!parsed) {
      console.error(`[invalid_output] ${provider}: ${raw.slice(0, 300)}`);
      return res.status(502).json({ error: 'invalid_output' });
    }
    if (parsed.notTable) {
      console.error(`[not_a_table] ${provider}`);
      return res.status(422).json({ error: 'not_a_table' });
    }
    console.log(`[ok] ${provider} ${Date.now() - started}ms ${parsed.move}`);
    return res.json({ move: parsed.move });
  } catch (error) {
    const status = error.status || 502;
    console.error(`[error] ${provider} ${status}: ${error.message}`);
    return res.status(status).json({
      error: status === 503 ? error.message : 'provider_error',
    });
  }
});

app.use((error, req, res, next) => {
  if (error.type === 'entity.too.large') {
    return res.status(413).json({ error: 'image_too_large' });
  }
  if (error instanceof SyntaxError) {
    return res.status(400).json({ error: 'invalid_json' });
  }
  console.error(error);
  return res.status(500).json({ error: 'internal' });
});

app.listen(PORT, () => {
  console.log(`PokerScan AI backend escuchando en :${PORT}`);
  if (!GEMINI_API_KEY && !OPENAI_API_KEY) {
    console.warn('Aviso: no hay GEMINI_API_KEY ni OPENAI_API_KEY en el entorno.');
  }
});
