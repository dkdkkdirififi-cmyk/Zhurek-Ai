# ZHUREK AI Backend Proxy

This lightweight, zero-dependency Node.js 20+ server keeps `OPENROUTER_API_KEY` completely off the Android client while streaming Server-Sent Events (SSE) for Kazakh, Russian, and English AI responses.

## Run Locally

```bash
export OPENROUTER_API_KEY="sk-or-v1-..."
export ALLOWED_APP_TOKEN="optional-client-token"
export PORT=8787
node openrouter-proxy.mjs
```

## Endpoints

- `GET /health` — Readiness check (`{ status: "ok", configured: true }`)
- `GET /v1/models` — Returns OpenRouter model catalog
- `POST /v1/chat/completions` — Proxies chat completions with full SSE streaming passthrough
- `POST /v1/images/generations` — Proxies multimodal image generation via OpenRouter (`modalities: ["image", "text"]`)

## Connecting the Android App

Set `OPENROUTER_BACKEND_URL=https://your-deployed-proxy.example.com` at build time (or configure the proxy base URL in your deployment environment). When present, the Android app routes all traffic through this backend proxy and never sends an OpenRouter API key from the device.
