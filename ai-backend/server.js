import http from "node:http";
import { timingSafeEqual } from "node:crypto";

const PORT = Number(process.env.PORT || 8787);
const HOST = process.env.HOST || "127.0.0.1";
const API_KEY = process.env.OPENAI_API_KEY || "";
const APP_TOKEN = process.env.MASTER_APP_TOKEN || "";
const MODEL = process.env.OPENAI_MODEL || "gpt-4.1-mini";
const SYSTEM_PROMPT = process.env.MASTER_SYSTEM_PROMPT || "Você é o atendente virtual do MASTER RESPONDE. Responda em português brasileiro, com clareza e educação. Não invente informações comerciais ou dados de clientes.";
const MAX_PER_MINUTE = Number(process.env.MAX_REQUESTS_PER_MINUTE || 30);
const buckets = new Map();

function send(res, status, data) {
  const body = JSON.stringify(data);
  res.writeHead(status, { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" });
  res.end(body);
}
function safeEqual(a, b) {
  const x = Buffer.from(String(a || ""));
  const y = Buffer.from(String(b || ""));
  return x.length === y.length && timingSafeEqual(x, y);
}
function allowed(req) {
  const key = String(req.headers["x-master-token"] || "");
  if (!APP_TOKEN || !safeEqual(key, APP_TOKEN)) return false;
  const ip = req.socket.remoteAddress || "unknown";
  const now = Date.now();
  const recent = (buckets.get(ip) || []).filter(t => now - t < 60000);
  if (recent.length >= MAX_PER_MINUTE) return false;
  recent.push(now);
  buckets.set(ip, recent);
  return true;
}
async function readJson(req) {
  let raw = "";
  for await (const chunk of req) {
    raw += chunk;
    if (raw.length > 16000) throw new Error("PAYLOAD_TOO_LARGE");
  }
  return JSON.parse(raw || "{}");
}
function extractText(data) {
  if (typeof data.output_text === "string" && data.output_text.trim()) return data.output_text.trim();
  const parts = [];
  for (const item of data.output || []) {
    for (const content of item.content || []) {
      if (content.type === "output_text" && content.text) parts.push(content.text);
    }
  }
  return parts.join("\n").trim();
}

const server = http.createServer(async (req, res) => {
  if (req.method === "GET" && req.url === "/health") return send(res, 200, { ok: true, service: "master-responde-ai" });
  if (req.method !== "POST" || req.url !== "/v1/assistant/reply") return send(res, 404, { error: "not_found" });
  if (!allowed(req)) return send(res, 401, { error: "unauthorized_or_rate_limited" });
  if (!API_KEY) return send(res, 503, { error: "openai_api_key_not_configured" });

  try {
    const body = await readJson(req);
    const message = String(body.message || "").trim();
    if (!message || message.length > 4000) return send(res, 400, { error: "invalid_message" });

    const history = Array.isArray(body.history) ? body.history.slice(-12) : [];
    const input = [];
    for (const item of history) {
      if (!item || !["user", "assistant"].includes(item.role)) continue;
      const content = String(item.content || "").trim().slice(0, 2000);
      if (content) input.push({ role: item.role, content });
    }
    input.push({ role: "user", content: message });

    const upstream = await fetch("https://api.openai.com/v1/responses", {
      method: "POST",
      headers: { "authorization": `Bearer ${API_KEY}`, "content-type": "application/json" },
      body: JSON.stringify({
        model: MODEL,
        instructions: SYSTEM_PROMPT,
        input,
        store: false,
        max_output_tokens: 500
      }),
      signal: AbortSignal.timeout(30000)
    });
    const result = await upstream.json().catch(() => ({}));
    if (!upstream.ok) {
      console.error("OpenAI API error:", upstream.status, result.error?.type || "unknown");
      return send(res, 502, { error: "ai_provider_error", status: upstream.status });
    }
    const reply = extractText(result);
    if (!reply) return send(res, 502, { error: "empty_ai_response" });
    return send(res, 200, { reply, model: MODEL });
  } catch (error) {
    if (error.message === "PAYLOAD_TOO_LARGE") return send(res, 413, { error: "payload_too_large" });
    if (error.name === "TimeoutError") return send(res, 504, { error: "ai_timeout" });
    console.error("Request error:", error.message);
    return send(res, 400, { error: "invalid_request" });
  }
});

server.listen(PORT, HOST, () => console.log(`MASTER RESPONDE AI backend listening on ${HOST}:${PORT}`));
