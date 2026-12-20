/**
 * ZHUREK AI — Secure OpenRouter Streaming Proxy Backend (Node.js 20+, zero dependencies)
 *
 * Keeps OPENROUTER_API_KEY strictly on the server so the Android APK never contains credentials.
 * Supports:
 *   GET  /health                     -> Service status check
 *   GET  /v1/models                  -> Proxy OpenRouter available models
 *   POST /v1/chat/completions        -> Streaming SSE & non-streaming chat proxy (Kazakh/Russian/English)
 *   POST /v1/images/generations      -> Image generation proxy via OpenRouter chat/image models
 *
 * Environment variables:
 *   OPENROUTER_API_KEY   (required)  -> Your OpenRouter secret key
 *   PORT                 (optional)  -> Defaults to 8787
 *   ALLOWED_APP_TOKEN    (optional)  -> Bearer token required from mobile clients
 *   SITE_URL             (optional)  -> Sent as HTTP-Referer to OpenRouter
 *   SITE_NAME            (optional)  -> Sent as X-Title to OpenRouter (default: ZHUREK AI)
 *   RATE_LIMIT_PER_MIN   (optional)  -> Max requests per IP per minute (default: 40)
 */
import http from 'node:http';

const PORT = Number(process.env.PORT || 8787);
const OPENROUTER_BASE = 'https://openrouter.ai/api/v1';
const API_KEY = process.env.OPENROUTER_API_KEY || '';
const ALLOWED_APP_TOKEN = process.env.ALLOWED_APP_TOKEN || '';
const SITE_URL = process.env.SITE_URL || 'https://zhurek.ai';
const SITE_NAME = process.env.SITE_NAME || 'ZHUREK AI';
const RATE_LIMIT_PER_MIN = Number(process.env.RATE_LIMIT_PER_MIN || 40);

const rateBuckets = new Map();

function checkRateLimit(ip) {
  const now = Date.now();
  const windowMs = 60_000;
  const entry = rateBuckets.get(ip) || { count: 0, resetAt: now + windowMs };
  if (now > entry.resetAt) {
    entry.count = 0;
    entry.resetAt = now + windowMs;
  }
  entry.count += 1;
  rateBuckets.set(ip, entry);
  return entry.count <= RATE_LIMIT_PER_MIN;
}

function sendJson(res, status, payload) {
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store',
  });
  res.end(JSON.stringify(payload));
}

function readJsonBody(req, maxBytes = 2 * 1024 * 1024) {
  return new Promise((resolve, reject) => {
    let size = 0;
    const chunks = [];
    req.on('data', (chunk) => {
      size += chunk.length;
      if (size > maxBytes) {
        reject(new Error('PAYLOAD_TOO_LARGE'));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on('end', () => {
      try {
        const text = Buffer.concat(chunks).toString('utf8');
        resolve(text ? JSON.parse(text) : {});
      } catch {
        reject(new Error('INVALID_JSON'));
      }
    });
    req.on('error', reject);
  });
}

function openRouterHeaders(contentType = 'application/json') {
  return {
    Authorization: `Bearer ${API_KEY}`,
    'Content-Type': contentType,
    'HTTP-Referer': SITE_URL,
    'X-Title': SITE_NAME,
  };
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url || '/', `http://${req.headers.host || 'localhost'}`);
  const clientIp = String(req.headers['x-forwarded-for'] || req.socket.remoteAddress || 'local')
    .split(',')[0]
    .trim();

  if (req.method === 'GET' && url.pathname === '/health') {
    return sendJson(res, 200, {
      status: 'ok',
      service: 'zhurek-ai-openrouter-proxy',
      configured: Boolean(API_KEY),
    });
  }

  if (!checkRateLimit(clientIp)) {
    return sendJson(res, 429, { error: { message: 'Rate limit exceeded. Please try again shortly.' } });
  }

  if (ALLOWED_APP_TOKEN) {
    const auth = req.headers.authorization || '';
    if (auth !== `Bearer ${ALLOWED_APP_TOKEN}`) {
      return sendJson(res, 401, { error: { message: 'Unauthorized client request.' } });
    }
  }

  if (!API_KEY) {
    return sendJson(res, 503, { error: { message: 'OPENROUTER_API_KEY is not configured on backend server.' } });
  }

  try {
    if (req.method === 'GET' && url.pathname === '/v1/models') {
      const upstream = await fetch(`${OPENROUTER_BASE}/models`, {
        method: 'GET',
        headers: openRouterHeaders(),
      });
      const body = await upstream.text();
      res.writeHead(upstream.status, {
        'Content-Type': 'application/json; charset=utf-8',
        'Cache-Control': 'private, max-age=300',
      });
      return res.end(body);
    }

    if (req.method === 'POST' && url.pathname === '/v1/chat/completions') {
      const body = await readJsonBody(req);
      if (!body || !Array.isArray(body.messages) || typeof body.model !== 'string') {
        return sendJson(res, 400, { error: { message: 'Invalid chat request: model and messages[] are required.' } });
      }
      const isStream = Boolean(body.stream);
      const upstream = await fetch(`${OPENROUTER_BASE}/chat/completions`, {
        method: 'POST',
        headers: openRouterHeaders('application/json'),
        body: JSON.stringify(body),
      });

      if (!upstream.ok) {
        const errText = await upstream.text();
        res.writeHead(upstream.status, { 'Content-Type': 'application/json; charset=utf-8' });
        return res.end(errText);
      }

      if (isStream && upstream.body) {
        res.writeHead(200, {
          'Content-Type': 'text/event-stream; charset=utf-8',
          'Cache-Control': 'no-cache, no-transform',
          Connection: 'keep-alive',
          'X-Accel-Buffering': 'no',
        });
        const reader = upstream.body.getReader();
        req.on('close', () => reader.cancel().catch(() => {}));
        while (true) {
          const { done, value } = await reader.read();
          if (done) break;
          res.write(value);
        }
        return res.end();
      }

      const text = await upstream.text();
      res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
      return res.end(text);
    }

    if (req.method === 'POST' && url.pathname === '/v1/images/generations') {
      const body = await readJsonBody(req);
      if (!body || typeof body.prompt !== 'string' || !body.prompt.trim()) {
        return sendJson(res, 400, { error: { message: 'Invalid image request: prompt is required.' } });
      }
      const model = typeof body.model === 'string' && body.model.trim()
        ? body.model.trim()
        : 'google/gemini-2.5-flash-image-preview';

      const upstream = await fetch(`${OPENROUTER_BASE}/chat/completions`, {
        method: 'POST',
        headers: openRouterHeaders('application/json'),
        body: JSON.stringify({
          model,
          modalities: ['image', 'text'],
          messages: [{ role: 'user', content: body.prompt.trim() }],
        }),
      });
      const text = await upstream.text();
      res.writeHead(upstream.status, { 'Content-Type': 'application/json; charset=utf-8' });
      return res.end(text);
    }

    return sendJson(res, 404, { error: { message: 'Endpoint not found.' } });
  } catch (err) {
    if (err instanceof Error && err.message === 'PAYLOAD_TOO_LARGE') {
      return sendJson(res, 413, { error: { message: 'Request payload too large.' } });
    }
    if (err instanceof Error && err.message === 'INVALID_JSON') {
      return sendJson(res, 400, { error: { message: 'Malformed JSON body.' } });
    }
    console.error('[zhurek-proxy] upstream error:', err);
    return sendJson(res, 502, { error: { message: 'Upstream OpenRouter service unavailable.' } });
  }
});

server.listen(PORT, () => {
  console.log(`ZHUREK AI OpenRouter proxy listening on :${PORT} (configured=${Boolean(API_KEY)})`);
});
