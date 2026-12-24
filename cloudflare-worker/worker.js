/**
 * Hire Advocate — Secure Razorpay Backend (Cloudflare Worker, Zero Dependencies)
 *
 * Copy-paste this entire file into:
 * Cloudflare Dashboard -> Workers & Pages -> Create Worker -> Edit Code -> Deploy
 *
 * Required Environment Variables / Secrets (Workers -> Settings -> Variables and Secrets):
 *   - RAZORPAY_KEY_ID          (e.g. rzp_test_xxxxxxxx or rzp_live_xxxxxxxx)  [Encrypt/Secret]
 *   - RAZORPAY_KEY_SECRET      (Razorpay Key Secret)                          [Encrypt/Secret]
 * Optional:
 *   - RAZORPAY_WEBHOOK_SECRET  (for POST /webhook signature check)            [Encrypt/Secret]
 *   - FIREBASE_PROJECT_ID      (default: gen-lang-client-0915250513)
 *   - ALLOWED_ORIGINS          (comma-separated HTTPS origins for browser CORS)
 *
 * Endpoints:
 *   GET  /health           -> Mode & config check (never exposes secrets)
 *   POST /create-order     -> Creates Razorpay Order (requires Firebase Auth Bearer token)
 *   POST /verify-payment   -> Verifies HMAC-SHA256 + fetches Razorpay Payment (requires Bearer token)
 *   POST /refund           -> Issues Razorpay Refund (requires Bearer token)
 *   POST /webhook          -> Verifies X-Razorpay-Signature raw-body HMAC
 */

const DEFAULT_FIREBASE_PROJECT_ID = "gen-lang-client-0915250513";
const DEFAULT_ALLOWED_ORIGINS = [
  "https://hireadvocate.web.app",
  "https://hireadvocate.firebaseapp.com",
  "https://gen-lang-client-0915250513.web.app"
];
const JWK_URL = "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
const MAX_AMOUNT_INR = 60_000_000;

let jwkCache = { keys: null, expiresAt: 0 };

function getAllowedOrigins(env) {
  const custom = (env.ALLOWED_ORIGINS || "")
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean);
  return custom.length ? custom : DEFAULT_ALLOWED_ORIGINS;
}

function corsHeaders(request, env) {
  const origin = request.headers.get("Origin") || "";
  const allowed = getAllowedOrigins(env);
  const headers = {
    "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, Authorization",
    "Vary": "Origin"
  };
  if (origin && allowed.includes(origin)) {
    headers["Access-Control-Allow-Origin"] = origin;
  }
  return headers;
}

function jsonResponse(payload, status, request, env) {
  return new Response(JSON.stringify(payload), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      ...corsHeaders(request, env)
    }
  });
}

function base64UrlToUint8Array(str) {
  const pad = "=".repeat((4 - (str.length % 4)) % 4);
  const base64 = (str + pad).replace(/-/g, "+").replace(/_/g, "/");
  const binary = atob(base64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

function constantTimeEqualHex(a, b) {
  const x = String(a || "").toLowerCase();
  const y = String(b || "").toLowerCase();
  if (x.length !== y.length || x.length === 0) return false;
  let diff = 0;
  for (let i = 0; i < x.length; i++) {
    diff |= x.charCodeAt(i) ^ y.charCodeAt(i);
  }
  return diff === 0;
}

function bytesToHex(buf) {
  return Array.from(new Uint8Array(buf))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

async function hmacSha256Hex(secret, message) {
  const enc = new TextEncoder();
  const key = await crypto.subtle.importKey(
    "raw",
    enc.encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sig = await crypto.subtle.sign("HMAC", key, enc.encode(message));
  return bytesToHex(sig);
}

async function getFirebaseJwks() {
  const now = Date.now();
  if (jwkCache.keys && now < jwkCache.expiresAt) {
    return jwkCache.keys;
  }
  const res = await fetch(JWK_URL);
  if (!res.ok) {
    throw new Error("Unable to fetch Firebase public keys");
  }
  const data = await res.json();
  const cc = res.headers.get("Cache-Control") || "";
  const match = cc.match(/max-age=(\d+)/i);
  const maxAgeMs = match ? Math.min(Number(match[1]) * 1000, 6 * 3600 * 1000) : 3600 * 1000;
  jwkCache = { keys: data.keys || [], expiresAt: now + maxAgeMs };
  return jwkCache.keys;
}

async function verifyFirebaseIdToken(request, env) {
  const auth = request.headers.get("Authorization") || "";
  if (!auth.startsWith("Bearer ")) {
    throw new Error("Missing Firebase Authorization Bearer token");
  }
  const token = auth.slice(7).trim();
  const parts = token.split(".");
  if (parts.length !== 3) {
    throw new Error("Malformed JWT token");
  }

  const header = JSON.parse(new TextDecoder().decode(base64UrlToUint8Array(parts[0])));
  const payload = JSON.parse(new TextDecoder().decode(base64UrlToUint8Array(parts[1])));
  if (header.alg !== "RS256" || !header.kid) {
    throw new Error("Unsupported token signing algorithm");
  }

  const projectId = env.FIREBASE_PROJECT_ID || DEFAULT_FIREBASE_PROJECT_ID;
  const nowSec = Math.floor(Date.now() / 1000);
  if (payload.aud !== projectId) throw new Error("Invalid token audience");
  if (payload.iss !== `https://securetoken.google.com/${projectId}`) throw new Error("Invalid token issuer");
  if (typeof payload.exp !== "number" || payload.exp <= nowSec) throw new Error("Token expired");
  if (typeof payload.iat !== "number" || payload.iat > nowSec + 60) throw new Error("Invalid token issued-at");
  if (typeof payload.sub !== "string" || payload.sub.length < 1 || payload.sub.length > 128) {
    throw new Error("Invalid token subject");
  }

  const jwks = await getFirebaseJwks();
  const jwk = jwks.find((k) => k.kid === header.kid);
  if (!jwk) {
    // Force refresh once on key rotation
    jwkCache = { keys: null, expiresAt: 0 };
    const refreshed = await getFirebaseJwks();
    const retryJwk = refreshed.find((k) => k.kid === header.kid);
    if (!retryJwk) throw new Error("Signing key not found");
    return verifyJwtSignature(retryJwk, parts, payload);
  }
  return verifyJwtSignature(jwk, parts, payload);
}

async function verifyJwtSignature(jwk, parts, payload) {
  const key = await crypto.subtle.importKey(
    "jwk",
    jwk,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"]
  );
  const data = new TextEncoder().encode(`${parts[0]}.${parts[1]}`);
  const sig = base64UrlToUint8Array(parts[2]);
  const ok = await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, sig, data);
  if (!ok) throw new Error("Invalid token signature");
  return { uid: payload.sub, email: payload.email || "" };
}

function getRazorpayConfig(env) {
  const keyId = (env.RAZORPAY_KEY_ID || "").trim();
  const keySecret = (env.RAZORPAY_KEY_SECRET || "").trim();
  if (!keyId || !keySecret) {
    return { configured: false, mode: "unconfigured", keyId: "", keySecret: "" };
  }
  const mode = keyId.startsWith("rzp_live_") ? "live" : keyId.startsWith("rzp_test_") ? "test" : "unknown";
  return { configured: mode === "test" || mode === "live", mode, keyId, keySecret };
}

function razorpayAuthHeader(keyId, keySecret) {
  return "Basic " + btoa(`${keyId}:${keySecret}`);
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, "") || "/";

    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: corsHeaders(request, env) });
    }

    // 1. Health Check (no secrets exposed)
    if (request.method === "GET" && (path === "/" || path === "/health")) {
      const cfg = getRazorpayConfig(env);
      return jsonResponse({
        ok: true,
        service: "hire-advocate-razorpay-worker",
        configured: cfg.configured,
        mode: cfg.mode,
        webhookConfigured: Boolean((env.RAZORPAY_WEBHOOK_SECRET || "").trim()),
        firebaseProjectId: env.FIREBASE_PROJECT_ID || DEFAULT_FIREBASE_PROJECT_ID
      }, 200, request, env);
    }

    // 2. Webhook (authenticated by X-Razorpay-Signature raw-body HMAC)
    if (request.method === "POST" && path === "/webhook") {
      const webhookSecret = (env.RAZORPAY_WEBHOOK_SECRET || "").trim();
      if (!webhookSecret) {
        return jsonResponse({ error: "RAZORPAY_WEBHOOK_SECRET not configured" }, 503, request, env);
      }
      const sigHeader = request.headers.get("X-Razorpay-Signature") || "";
      const rawBody = await request.text();
      const expected = await hmacSha256Hex(webhookSecret, rawBody);
      if (!constantTimeEqualHex(expected, sigHeader)) {
        return jsonResponse({ error: "Invalid webhook signature" }, 401, request, env);
      }
      let event = {};
      try {
        event = JSON.parse(rawBody);
      } catch {
        return jsonResponse({ error: "Invalid JSON payload" }, 400, request, env);
      }
      return jsonResponse({ received: true, event: event.event || "unknown" }, 200, request, env);
    }

    // Authenticated endpoints require valid Razorpay secrets + Firebase Auth ID token
    const cfg = getRazorpayConfig(env);
    if (!cfg.configured) {
      return jsonResponse({
        error: "Razorpay keys are not configured on Cloudflare Worker. Set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET in Worker Secrets."
      }, 503, request, env);
    }

    let authUser;
    try {
      authUser = await verifyFirebaseIdToken(request, env);
    } catch (err) {
      return jsonResponse({ error: err.message || "Unauthorized" }, 401, request, env);
    }

    let body;
    try {
      body = await request.json();
    } catch {
      return jsonResponse({ error: "Invalid JSON request body" }, 400, request, env);
    }

    // 3. Create Order
    if (request.method === "POST" && path === "/create-order") {
      const amountInr = Number(body.amountInr);
      if (!Number.isInteger(amountInr) || amountInr < 1 || amountInr > MAX_AMOUNT_INR) {
        return jsonResponse({ error: "amountInr must be an integer between 1 and 60000000" }, 400, request, env);
      }
      const invoiceNumber = String(body.invoiceNumber || "INV").slice(0, 40).replace(/[^a-zA-Z0-9_-]/g, "");
      const enquiryId = String(body.enquiryId || "").slice(0, 128);
      const milestoneId = String(body.milestoneId || "").slice(0, 128);
      const idempotencyKey = String(body.idempotencyKey || "").slice(0, 80);
      const amountPaise = amountInr * 100;
      const receipt = (invoiceNumber || `HA_${Date.now()}`).slice(0, 40);

      const rzpRes = await fetch("https://api.razorpay.com/v1/orders", {
        method: "POST",
        headers: {
          "Authorization": razorpayAuthHeader(cfg.keyId, cfg.keySecret),
          "Content-Type": "application/json"
        },
        body: JSON.stringify({
          amount: amountPaise,
          currency: "INR",
          receipt,
          notes: {
            app: "Hire Advocate",
            uid: authUser.uid,
            enquiryId,
            milestoneId,
            invoiceNumber,
            idempotencyKey
          }
        })
      });

      const rzpData = await rzpRes.json().catch(() => ({}));
      if (!rzpRes.ok || !rzpData.id) {
        return jsonResponse({
          error: rzpData?.error?.description || "Failed to create Razorpay order",
          code: rzpData?.error?.code || "ORDER_CREATE_FAILED"
        }, 502, request, env);
      }

      return jsonResponse({
        orderId: rzpData.id,
        keyId: cfg.keyId,
        amountPaise: rzpData.amount,
        amountInr,
        currency: rzpData.currency || "INR",
        receipt: rzpData.receipt || receipt,
        mode: cfg.mode
      }, 200, request, env);
    }

    // 4. Verify Payment Signature & Cross-Check Payment Status
    if (request.method === "POST" && path === "/verify-payment") {
      const orderId = String(body.orderId || "").trim();
      const paymentId = String(body.paymentId || "").trim();
      const signature = String(body.signature || "").trim();
      const expectedAmountInr = Number(body.expectedAmountInr || 0);

      if (!/^order_[A-Za-z0-9]+$/.test(orderId) || !/^pay_[A-Za-z0-9]+$/.test(paymentId) || !signature) {
        return jsonResponse({ error: "Invalid orderId, paymentId, or signature" }, 400, request, env);
      }

      const expectedSig = await hmacSha256Hex(cfg.keySecret, `${orderId}|${paymentId}`);
      if (!constantTimeEqualHex(expectedSig, signature)) {
        return jsonResponse({ verified: false, error: "Signature mismatch" }, 400, request, env);
      }

      const payRes = await fetch(`https://api.razorpay.com/v1/payments/${encodeURIComponent(paymentId)}`, {
        headers: { "Authorization": razorpayAuthHeader(cfg.keyId, cfg.keySecret) }
      });
      const payData = await payRes.json().catch(() => ({}));
      if (!payRes.ok || !payData.id) {
        return jsonResponse({ verified: false, error: "Could not verify payment with Razorpay" }, 502, request, env);
      }
      if (payData.order_id !== orderId) {
        return jsonResponse({ verified: false, error: "Payment does not belong to this order" }, 400, request, env);
      }
      if (expectedAmountInr > 0 && Number(payData.amount) !== expectedAmountInr * 100) {
        return jsonResponse({ verified: false, error: "Paid amount does not match invoice amount" }, 400, request, env);
      }
      if (payData.status !== "captured" && payData.status !== "authorized") {
        return jsonResponse({ verified: false, error: `Payment status is ${payData.status}` }, 400, request, env);
      }

      return jsonResponse({
        verified: true,
        orderId,
        paymentId,
        signature,
        status: payData.status,
        amountInr: Math.round(Number(payData.amount) / 100),
        method: String(payData.method || "unknown"),
        mode: cfg.mode
      }, 200, request, env);
    }

    // 5. Issue Refund (Test/Live Razorpay Refund API)
    if (request.method === "POST" && path === "/refund") {
      const paymentId = String(body.paymentId || "").trim();
      const amountInr = Number(body.amountInr || 0);
      const reason = String(body.reason || "Client refund").slice(0, 200);
      if (!/^pay_[A-Za-z0-9]+$/.test(paymentId)) {
        return jsonResponse({ error: "Invalid paymentId" }, 400, request, env);
      }
      if (!Number.isInteger(amountInr) || amountInr < 1 || amountInr > MAX_AMOUNT_INR) {
        return jsonResponse({ error: "amountInr must be a positive integer" }, 400, request, env);
      }

      const refRes = await fetch(`https://api.razorpay.com/v1/payments/${encodeURIComponent(paymentId)}/refund`, {
        method: "POST",
        headers: {
          "Authorization": razorpayAuthHeader(cfg.keyId, cfg.keySecret),
          "Content-Type": "application/json"
        },
        body: JSON.stringify({
          amount: amountInr * 100,
          notes: {
            app: "Hire Advocate",
            uid: authUser.uid,
            reason
          }
        })
      });
      const refData = await refRes.json().catch(() => ({}));
      if (!refRes.ok || !refData.id) {
        return jsonResponse({
          error: refData?.error?.description || "Failed to initiate refund"
        }, 502, request, env);
      }
      return jsonResponse({
        refundId: refData.id,
        status: refData.status || "processed",
        amountInr: Math.round(Number(refData.amount || amountInr * 100) / 100),
        mode: cfg.mode
      }, 200, request, env);
    }

    return jsonResponse({ error: "Not found" }, 404, request, env);
  }
};
