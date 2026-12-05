"use strict";
const http = require("node:http");
const crypto = require("node:crypto");
const PORT = Number(process.env.PORT || 10000);
const API_KEY = process.env.PAGGPAY_API_KEY;
const API_BASE_URL = (process.env.PAGGPAY_BASE_URL || "https://sandbox-api.paggpay.com/v1").replace(/\/$/, "");
const APP_API_KEY = process.env.MASTER_RESPONDE_API_KEY;
const WEBHOOK_SECRET = process.env.PAGGPAY_WEBHOOK_SIGNING_SECRET;
const WEBHOOK_TOLERANCE_SECONDS = Number(process.env.WEBHOOK_TOLERANCE_SECONDS || 300);
const ALLOWED_ORIGIN = process.env.ALLOWED_ORIGIN || "";
const SUPABASE_URL = (process.env.SUPABASE_URL || "").replace(/\/$/, "");
const SUPABASE_SERVICE_ROLE_KEY = process.env.SUPABASE_SERVICE_ROLE_KEY;

function send(res, status, body) {
  const payload = JSON.stringify(body);
  res.writeHead(status, {"content-type":"application/json; charset=utf-8","content-length":Buffer.byteLength(payload),"cache-control":"no-store","x-content-type-options":"nosniff"});
  res.end(payload);
}
function readBody(req, limit = 64 * 1024) {
  return new Promise((resolve, reject) => {
    let size = 0; const chunks = [];
    req.on("data", chunk => {
      size += chunk.length;
      if (size > limit) { reject(new Error("BODY_TOO_LARGE")); req.destroy(); return; }
      chunks.push(chunk);
    });
    req.on("end", () => resolve(Buffer.concat(chunks)));
    req.on("error", reject);
  });
}
function authorized(req) {
  const supplied = req.headers["x-master-api-key"];
  if (typeof supplied !== "string" || !APP_API_KEY) return false;
  const a = Buffer.from(supplied), b = Buffer.from(APP_API_KEY);
  return a.length === b.length && crypto.timingSafeEqual(a, b);
}
function validWebhookSignature(rawBody, header, version) {
  if (!WEBHOOK_SECRET || typeof header !== "string" || version !== "v1") return false;
  const parts = Object.fromEntries(header.split(",").map(part => {
    const i = part.indexOf("=");
    return i < 0 ? ["",""] : [part.slice(0,i).trim(),part.slice(i+1).trim()];
  }));
  const timestamp = parts.t, signature = parts.v1;
  if (!timestamp || !/^\d+$/.test(timestamp) || !/^[a-f0-9]{64}$/i.test(signature || "")) return false;
  if (Math.abs(Math.floor(Date.now()/1000) - Number(timestamp)) > WEBHOOK_TOLERANCE_SECONDS) return false;
  const expected = crypto.createHmac("sha256", WEBHOOK_SECRET)
    .update(Buffer.concat([Buffer.from(timestamp+"."), rawBody])).digest("hex");
  const a = Buffer.from(expected,"hex"), b = Buffer.from(signature,"hex");
  return a.length === b.length && crypto.timingSafeEqual(a,b);
}
async function supabaseInsert(table, rows, onConflict, resolution = "ignore-duplicates") {
  if (!SUPABASE_URL || !SUPABASE_SERVICE_ROLE_KEY) throw new Error("SUPABASE_NOT_CONFIGURED");
  const url = new URL(SUPABASE_URL + "/rest/v1/" + table);
  if (onConflict) url.searchParams.set("on_conflict", onConflict);
  const response = await fetch(url, {
    method: "POST",
    headers: {
      "apikey": SUPABASE_SERVICE_ROLE_KEY,
      "authorization": "Bearer " + SUPABASE_SERVICE_ROLE_KEY,
      "content-type": "application/json",
      "prefer": "resolution=" + resolution + ",return=minimal"
    },
    body: JSON.stringify(rows),
    signal: AbortSignal.timeout(15000)
  });
  if (!response.ok) {
    const detail = await response.text();
    const error = new Error("SUPABASE_WRITE_FAILED");
    error.status = response.status;
    error.details = detail.slice(0, 500);
    throw error;
  }
}
async function paggpayRequest(path, options = {}) {
  if (!API_KEY) throw new Error("PAGGPAY_API_KEY_NOT_CONFIGURED");
  const response = await fetch(API_BASE_URL+path,{
    method:options.method||"GET",
    headers:{"authorization":"Bearer "+API_KEY,"accept":"application/json",...(options.body?{"content-type":"application/json"}:{})},
    ...(options.body?{body:JSON.stringify(options.body)}:{}),
    signal:AbortSignal.timeout(20000)
  });
  const text = await response.text(); let data;
  try { data = text ? JSON.parse(text) : {}; } catch { throw new Error("PAGGPAY_INVALID_RESPONSE"); }
  if (!response.ok) {
    const error = new Error("PAGGPAY_REQUEST_FAILED");
    error.status=response.status; error.details=data; throw error;
  }
  return data;
}
const server = http.createServer(async (req,res) => {
  if (ALLOWED_ORIGIN && req.headers.origin === ALLOWED_ORIGIN) {
    res.setHeader("access-control-allow-origin",ALLOWED_ORIGIN);
    res.setHeader("vary","Origin");
    res.setHeader("access-control-allow-headers","content-type,x-master-api-key");
    res.setHeader("access-control-allow-methods","GET,POST,OPTIONS");
  }
  if (req.method==="OPTIONS") return send(res,200,{ok:true});
  const url = new URL(req.url,"http://localhost");
  if (req.method==="GET" && url.pathname==="/health")
    return send(res,200,{status:"ok",service:"master-responde-paggone",environment:API_BASE_URL.includes("sandbox")?"sandbox":"production"});

  if (req.method==="POST" && url.pathname==="/webhooks/paggone") {
    try {
      const raw=await readBody(req);
      if (!validWebhookSignature(raw,req.headers["x-paggpay-webhook-signature"],req.headers["x-paggpay-webhook-signature-version"]))
        return send(res,401,{error:"invalid_webhook_signature"});
      let event;
      try { event=JSON.parse(raw.toString("utf8")); }
      catch { return send(res,400,{error:"invalid_json"}); }
      const eventId = typeof event.id === "string" && event.id.trim()
        ? event.id.trim()
        : crypto.createHash("sha256").update(raw).digest("hex");
      const eventType = typeof event.type === "string" ? event.type :
        (typeof event.event === "string" ? event.event : "unknown");
      await supabaseInsert("paggone_webhook_events", [{
        provider_event_id: eventId,
        event_type: eventType,
        payload: event
      }], "provider_event_id", "ignore-duplicates");
      return send(res,200,{received:true,event_id:eventId,event:eventType,persisted:true});
    } catch(error) {
      return send(res,error.message==="BODY_TOO_LARGE"?413:500,{error:"webhook_processing_error"});
    }
  }

  if (req.method==="POST" && url.pathname==="/api/pix") {
    if (!authorized(req)) return send(res,401,{error:"unauthorized"});
    try {
      const raw=await readBody(req); let input;
      try { input=JSON.parse(raw.toString("utf8")); }
      catch { return send(res,400,{error:"invalid_json"}); }
      const value=Number(input.value);
      if (!Number.isSafeInteger(value)||value<1)
        return send(res,422,{error:"value_must_be_positive_integer_in_cents"});
      const payload={value,currency_code:"BRL",
        ...(typeof input.reference_id==="string"&&input.reference_id.trim()?{reference_id:input.reference_id.trim().slice(0,120)}:{}),
        ...(typeof input.description==="string"&&input.description.trim()?{description:input.description.trim().slice(0,255)}:{}),
        ...(typeof input.payer_name==="string"&&input.payer_name.trim()?{payer_name:input.payer_name.trim().slice(0,120)}:{}),
        ...(typeof input.payer_email==="string"&&input.payer_email.trim()?{payer_email:input.payer_email.trim().slice(0,254)}:{}),
        ...(typeof input.payer_phone==="string"&&input.payer_phone.trim()?{payer_phone:input.payer_phone.trim().slice(0,30)}:{}),
        ...(process.env.PAGGPAY_WEBHOOK_URL?{webhook_url:process.env.PAGGPAY_WEBHOOK_URL}:{})};
      const providerResponse = await paggpayRequest("/pix",{method:"POST",body:payload});
      const providerPaymentId = providerResponse && (
        providerResponse.id || providerResponse.data?.id || providerResponse.pix?.id
      );
      if (typeof providerPaymentId === "string" && providerPaymentId.trim()) {
        await supabaseInsert("paggone_payments", [{
          provider_payment_id: providerPaymentId.trim(),
          reference_id: payload.reference_id || null,
          amount_cents: value,
          currency: "BRL",
          status: "pending",
          provider_payload: providerResponse
        }], "provider_payment_id", "ignore-duplicates");
      }
      return send(res,201,providerResponse);
    } catch(error) {
      return send(res,502,{error:error.message,provider_status:error.status||null,provider_details:error.details||null});
    }
  }

  const pixMatch=url.pathname.match(/^\/api\/pix\/([A-Za-z0-9_-]+)$/);
  if (req.method==="GET"&&pixMatch) {
    if (!authorized(req)) return send(res,401,{error:"unauthorized"});
    try { return send(res,200,await paggpayRequest("/pix/"+encodeURIComponent(pixMatch[1]))); }
    catch(error) { return send(res,502,{error:error.message,provider_status:error.status||null,provider_details:error.details||null}); }
  }
  return send(res,404,{error:"not_found"});
});
server.listen(PORT,"0.0.0.0",()=>console.log("MASTER RESPONDE paggOne backend listening on "+PORT));
