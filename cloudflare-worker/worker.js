/**
 * Hire Advocate — Hardened Razorpay Backend (Cloudflare Worker, Zero Dependencies)
 *
 * Security Safeguards:
 *   - Firebase Auth RS256 ID Token verification via Google JWKs (cached, key-rotation safe)
 *   - Strict Order <-> User UID <-> Payment Document <-> Exact INR Amount binding
 *   - Admin-only /refund (verified email allowlist + optional X-Admin-Key) with remaining-balance check
 *   - Constant-time HMAC-SHA256 verification for both /verify-payment and /webhook
 *   - Strict CORS allowlist (no wildcard '*' on authenticated endpoints)
 *   - Sliding-window per-UID & per-IP rate limiting + request body size caps
 *   - Hardened security response headers (HSTS, nosniff, DENY framing, no-referrer, no-store)
 *
 * Required Secrets (Cloudflare Dashboard -> Settings -> Variables and Secrets):
 *   - RAZORPAY_KEY_ID          (rzp_test_... or rzp_live_...)  [Secret]
 *   - RAZORPAY_KEY_SECRET      (Razorpay Key Secret)            [Secret]
 * Optional:
 *   - RAZORPAY_WEBHOOK_SECRET  (for POST /webhook HMAC check)   [Secret]
 *   - ADMIN_EMAILS             (comma-separated verified admin emails)
 *   - ADMIN_API_KEY            (optional extra X-Admin-Key for /refund) [Secret]
 *   - FIREBASE_PROJECT_ID      (default: gen-lang-client-0915250513)
 *   - ALLOWED_ORIGINS          (comma-separated HTTPS origins for browser CORS)
 */

const DEFAULT_FIREBASE_PROJECT_ID = "gen-lang-client-0915250513";
const DEFAULT_ADMIN_EMAILS = ["marutinandancheritabletrustb@gmail.com"];
const DEFAULT_ALLOWED_ORIGINS = [
  "https://hireadvocate.web.app",
  "https://hireadvocate.firebaseapp.com",
  "https://gen-lang-client-0915250513.web.app"
];
const JWK_URL = "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
const MAX_AMOUNT_INR = 60_000_000;
const MAX_JSON_BODY_BYTES = 16_384;
const MAX_WEBHOOK_BODY_BYTES = 262_144;
const RATE_WINDOW_MS = 60_000;

let jwkCache = { keys: null, expiresAt: 0 };
const rateBuckets = new Map();

function getAllowedOrigins(env) {
  const custom = (env.ALLOWED_ORIGINS || "")
    .split(",")
    .map((s) => s.trim())
    .filter((s) => s.startsWith("https://"));
  return custom.length ? custom : DEFAULT_ALLOWED_ORIGINS;
}

function getAdminEmails(env) {
  const custom = (env.ADMIN_EMAILS || "")
    .split(",")
    .map((s) => s.trim().toLowerCase())
    .filter(Boolean);
  return custom.length ? custom : DEFAULT_ADMIN_EMAILS;
}

function securityHeaders() {
  return {
    "X-Content-Type-Options": "nosniff",
    "X-Frame-Options": "DENY",
    "Referrer-Policy": "no-referrer",
    "Strict-Transport-Security": "max-age=31536000; includeSubDomains"
  };
}

function corsHeaders(request, env) {
  const origin = request.headers.get("Origin") || "";
  const allowed = getAllowedOrigins(env);
  const headers = {
    "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, Authorization, X-Admin-Key",
    "Vary": "Origin"
  };
  if (origin && allowed.includes(origin)) {
    headers["Access-Control-Allow-Origin"] = origin;
  }
  return headers;
}

function isOriginAllowedIfPresent(request, env) {
  const origin = request.headers.get("Origin");
  if (!origin) return true; // Native Android OkHttp requests omit Origin
  return getAllowedOrigins(env).includes(origin);
}

function jsonResponse(payload, status, request, env) {
  return new Response(JSON.stringify(payload), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      ...securityHeaders(),
      ...corsHeaders(request, env)
    }
  });
}

function checkRateLimit(bucketKey, maxRequests) {
  const now = Date.now();
  if (rateBuckets.size > 2000) {
    for (const [k, v] of rateBuckets.entries()) {
      if (now > v.resetAt) rateBuckets.delete(k);
    }
  }
  const existing = rateBuckets.get(bucketKey);
  if (!existing || now > existing.resetAt) {
    rateBuckets.set(bucketKey, { count: 1, resetAt: now + RATE_WINDOW_MS });
    return true;
  }
  if (existing.count >= maxRequests) return false;
  existing.count += 1;
  return true;
}

function getClientIp(request) {
  return (
    request.headers.get("CF-Connecting-IP") ||
    (request.headers.get("X-Forwarded-For") || "").split(",")[0].trim() ||
    "unknown"
  ).slice(0, 64);
}

function isSafeId(val, maxLen = 128) {
  return typeof val === "string" && val.length >= 1 && val.length <= maxLen && /^[A-Za-z0-9_-]+$/.test(val);
}

function constantTimeEqualString(a, b) {
  const x = String(a || "");
  const y = String(b || "");
  if (x.length !== y.length || x.length === 0) return false;
  let diff = 0;
  for (let i = 0; i < x.length; i++) {
    diff |= x.charCodeAt(i) ^ y.charCodeAt(i);
  }
  return diff === 0;
}

function constantTimeEqualHex(a, b) {
  return constantTimeEqualString(String(a || "").toLowerCase(), String(b || "").toLowerCase());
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

async function readBoundedText(request, maxBytes) {
  const contentLength = Number(request.headers.get("Content-Length") || 0);
  if (Number.isFinite(contentLength) && contentLength > maxBytes) {
    throw new Error("PAYLOAD_TOO_LARGE");
  }
  const text = await request.text();
  if (new TextEncoder().encode(text).length > maxBytes) {
    throw new Error("PAYLOAD_TOO_LARGE");
  }
  return text;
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
  return {
    uid: payload.sub,
    email: typeof payload.email === "string" ? payload.email.toLowerCase() : "",
    emailVerified: payload.email_verified === true
  };
}

async function verifyFirebaseIdToken(request, env) {
  const auth = request.headers.get("Authorization") || "";
  if (!auth.startsWith("Bearer ")) {
    throw new Error("Missing Firebase Authorization Bearer token");
  }
  const token = auth.slice(7).trim();
  if (token.length < 40 || token.length > 4096) {
    throw new Error("Malformed token length");
  }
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
  if (typeof payload.auth_time !== "number" || payload.auth_time > nowSec + 60) throw new Error("Invalid token auth_time");
  if (typeof payload.sub !== "string" || payload.sub.length < 1 || payload.sub.length > 128) {
    throw new Error("Invalid token subject");
  }

  const jwks = await getFirebaseJwks();
  const jwk = jwks.find((k) => k.kid === header.kid);
  if (!jwk) {
    jwkCache = { keys: null, expiresAt: 0 };
    const refreshed = await getFirebaseJwks();
    const retryJwk = refreshed.find((k) => k.kid === header.kid);
    if (!retryJwk) throw new Error("Signing key not found");
    return verifyJwtSignature(retryJwk, parts, payload);
  }
  return verifyJwtSignature(jwk, parts, payload);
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
    const ip = getClientIp(request);

    if (request.method === "OPTIONS") {
      if (!isOriginAllowedIfPresent(request, env)) {
        return jsonResponse({ error: "Origin not allowed" }, 403, request, env);
      }
      return new Response(null, { status: 204, headers: { ...securityHeaders(), ...corsHeaders(request, env) } });
    }

    // 1. Health Check (never exposes secrets)
    if (request.method === "GET" && (path === "/" || path === "/health")) {
      if (!checkRateLimit(`health:${ip}`, 60)) {
        return jsonResponse({ error: "Too many requests" }, 429, request, env);
      }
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

    // 2. Webhook (authenticated strictly by X-Razorpay-Signature raw-body HMAC)
    if (request.method === "POST" && path === "/webhook") {
      if (!checkRateLimit(`webhook:${ip}`, 120)) {
        return jsonResponse({ error: "Too many requests" }, 429, request, env);
      }
      const webhookSecret = (env.RAZORPAY_WEBHOOK_SECRET || "").trim();
      if (!webhookSecret) {
        return jsonResponse({ error: "RAZORPAY_WEBHOOK_SECRET not configured" }, 503, request, env);
      }
      const sigHeader = (request.headers.get("X-Razorpay-Signature") || "").trim();
      if (!/^[a-fA-F0-9]{64}$/.test(sigHeader)) {
        return jsonResponse({ error: "Missing or malformed webhook signature" }, 401, request, env);
      }
      let rawBody;
      try {
        rawBody = await readBoundedText(request, MAX_WEBHOOK_BODY_BYTES);
      } catch {
        return jsonResponse({ error: "Webhook payload too large" }, 413, request, env);
      }
      const expected = await hmacSha256Hex(webhookSecret, rawBody);
      if (!constantTimeEqualHex(expected, sigHeader)) {
        return jsonResponse({ error: "Invalid webhook signature" }, 401, request, env);
      }
      let event;
      try {
        event = JSON.parse(rawBody);
        if (!event || typeof event !== "object" || Array.isArray(event)) {
          throw new Error("Invalid shape");
        }
      } catch {
        return jsonResponse({ error: "Invalid JSON payload" }, 400, request, env);
      }
      return jsonResponse({ received: true, event: String(event.event || "unknown").slice(0, 64) }, 200, request, env);
    }

    // Reject disallowed browser origins on authenticated routes
    if (!isOriginAllowedIfPresent(request, env)) {
      return jsonResponse({ error: "Origin not allowed" }, 403, request, env);
    }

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

    const contentType = (request.headers.get("Content-Type") || "").toLowerCase();
    if (!contentType.includes("application/json")) {
      return jsonResponse({ error: "Content-Type must be application/json" }, 415, request, env);
    }

    let body;
    try {
      const raw = await readBoundedText(request, MAX_JSON_BODY_BYTES);
      body = JSON.parse(raw);
      if (!body || typeof body !== "object" || Array.isArray(body)) {
        return jsonResponse({ error: "JSON body must be an object" }, 400, request, env);
      }
    } catch (err) {
      const status = err.message === "PAYLOAD_TOO_LARGE" ? 413 : 400;
      return jsonResponse({ error: status === 413 ? "Request body too large" : "Invalid JSON request body" }, status, request, env);
    }

    // 3. Create Order (bound to caller UID, paymentDocId, enquiryId & exact INR amount)
    if (request.method === "POST" && path === "/create-order") {
      if (!checkRateLimit(`order:${authUser.uid}:${ip}`, 20)) {
        return jsonResponse({ error: "Rate limit exceeded. Please wait a minute and retry." }, 429, request, env);
      }
      const amountInr = Number(body.amountInr);
      if (!Number.isInteger(amountInr) || amountInr < 1 || amountInr > MAX_AMOUNT_INR) {
        return jsonResponse({ error: "amountInr must be an integer between 1 and 60000000" }, 400, request, env);
      }
      const enquiryId = String(body.enquiryId || "").trim();
      const paymentDocId = String(body.paymentDocId || "").trim();
      const milestoneId = String(body.milestoneId || "").trim();
      if (!isSafeId(enquiryId) || (paymentDocId && !isSafeId(paymentDocId)) || (milestoneId && !isSafeId(milestoneId))) {
        return jsonResponse({ error: "Invalid enquiryId, paymentDocId, or milestoneId" }, 400, request, env);
      }
      const invoiceNumber = String(body.invoiceNumber || "INV").slice(0, 40).replace(/[^a-zA-Z0-9_-]/g, "");
      const idempotencyKey = String(body.idempotencyKey || "").slice(0, 80).replace(/[^a-zA-Z0-9_-]/g, "");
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
            paymentDocId,
            milestoneId,
            invoiceNumber,
            expectedAmountInr: String(amountInr),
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
        paymentDocId,
        enquiryId,
        mode: cfg.mode
      }, 200, request, env);
    }

    // 4. Verify Payment Signature & Cross-Check Order Ownership, Payment Doc, Amount & Status
    if (request.method === "POST" && path === "/verify-payment") {
      if (!checkRateLimit(`verify:${authUser.uid}:${ip}`, 30)) {
        return jsonResponse({ error: "Rate limit exceeded. Please wait a minute and retry." }, 429, request, env);
      }
      const orderId = String(body.orderId || "").trim();
      const paymentId = String(body.paymentId || "").trim();
      const signature = String(body.signature || "").trim();
      const expectedAmountInr = Number(body.expectedAmountInr);
      const expectedPaymentDocId = String(body.paymentDocId || "").trim();
      const expectedEnquiryId = String(body.enquiryId || "").trim();

      if (!/^order_[A-Za-z0-9]+$/.test(orderId) || !/^pay_[A-Za-z0-9]+$/.test(paymentId) || !/^[a-fA-F0-9]{64}$/.test(signature)) {
        return jsonResponse({ verified: false, error: "Invalid orderId, paymentId, or signature format" }, 400, request, env);
      }
      if (!Number.isInteger(expectedAmountInr) || expectedAmountInr < 1 || expectedAmountInr > MAX_AMOUNT_INR) {
        return jsonResponse({ verified: false, error: "Valid expectedAmountInr is required" }, 400, request, env);
      }

      const expectedSig = await hmacSha256Hex(cfg.keySecret, `${orderId}|${paymentId}`);
      if (!constantTimeEqualHex(expectedSig, signature)) {
        return jsonResponse({ verified: false, error: "Signature mismatch" }, 400, request, env);
      }

      const authHdr = { "Authorization": razorpayAuthHeader(cfg.keyId, cfg.keySecret) };
      const [payRes, orderRes] = await Promise.all([
        fetch(`https://api.razorpay.com/v1/payments/${encodeURIComponent(paymentId)}`, { headers: authHdr }),
        fetch(`https://api.razorpay.com/v1/orders/${encodeURIComponent(orderId)}`, { headers: authHdr })
      ]);
      const payData = await payRes.json().catch(() => ({}));
      const orderData = await orderRes.json().catch(() => ({}));

      if (!payRes.ok || !payData.id || !orderRes.ok || !orderData.id) {
        return jsonResponse({ verified: false, error: "Could not verify payment and order with Razorpay" }, 502, request, env);
      }

      const notes = orderData.notes || {};
      if (notes.app !== "Hire Advocate" || notes.uid !== authUser.uid) {
        return jsonResponse({ verified: false, error: "Order does not belong to the signed-in user" }, 403, request, env);
      }
      if (expectedPaymentDocId && notes.paymentDocId && notes.paymentDocId !== expectedPaymentDocId) {
        return jsonResponse({ verified: false, error: "Order is bound to a different invoice" }, 403, request, env);
      }
      if (expectedEnquiryId && notes.enquiryId && notes.enquiryId !== expectedEnquiryId) {
        return jsonResponse({ verified: false, error: "Order is bound to a different legal matter" }, 403, request, env);
      }
      if (payData.order_id !== orderId) {
        return jsonResponse({ verified: false, error: "Payment does not belong to this order" }, 400, request, env);
      }
      if (payData.currency !== "INR" || orderData.currency !== "INR") {
        return jsonResponse({ verified: false, error: "Invalid currency — INR required" }, 400, request, env);
      }
      if (Number(payData.amount) !== expectedAmountInr * 100 || Number(orderData.amount) !== expectedAmountInr * 100) {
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
        paymentDocId: String(notes.paymentDocId || ""),
        enquiryId: String(notes.enquiryId || ""),
        mode: cfg.mode
      }, 200, request, env);
    }

    // 5. Issue Refund (STRICTLY Admin-Only with Verified Email + Remaining-Balance Check)
    if (request.method === "POST" && path === "/refund") {
      if (!checkRateLimit(`refund:${authUser.uid}:${ip}`, 10)) {
        return jsonResponse({ error: "Rate limit exceeded for refunds." }, 429, request, env);
      }
      const adminEmails = getAdminEmails(env);
      const isVerifiedAdmin = authUser.emailVerified && adminEmails.includes(authUser.email);
      const configuredAdminKey = (env.ADMIN_API_KEY || "").trim();
      const providedAdminKey = (request.headers.get("X-Admin-Key") || "").trim();
      const adminKeyOk = !configuredAdminKey || constantTimeEqualString(configuredAdminKey, providedAdminKey);

      if (!isVerifiedAdmin || !adminKeyOk) {
        return jsonResponse({ error: "Forbidden: Only a verified Super Admin may initiate gateway refunds." }, 403, request, env);
      }

      const paymentId = String(body.paymentId || "").trim();
      const amountInr = Number(body.amountInr || 0);
      const reason = String(body.reason || "Admin authorized refund").slice(0, 200);
      if (!/^pay_[A-Za-z0-9]+$/.test(paymentId)) {
        return jsonResponse({ error: "Invalid paymentId" }, 400, request, env);
      }
      if (!Number.isInteger(amountInr) || amountInr < 1 || amountInr > MAX_AMOUNT_INR) {
        return jsonResponse({ error: "amountInr must be a positive integer" }, 400, request, env);
      }

      const authHdr = { "Authorization": razorpayAuthHeader(cfg.keyId, cfg.keySecret) };
      const payCheckRes = await fetch(`https://api.razorpay.com/v1/payments/${encodeURIComponent(paymentId)}`, { headers: authHdr });
      const payCheck = await payCheckRes.json().catch(() => ({}));
      if (!payCheckRes.ok || !payCheck.id) {
        return jsonResponse({ error: "Unable to verify payment before refund" }, 502, request, env);
      }
      if (payCheck.status !== "captured") {
        return jsonResponse({ error: `Only captured payments can be refunded (current status: ${payCheck.status}).` }, 400, request, env);
      }
      const requestedPaise = amountInr * 100;
      const alreadyRefundedPaise = Number(payCheck.amount_refunded || 0);
      const remainingPaise = Number(payCheck.amount || 0) - alreadyRefundedPaise;
      if (requestedPaise > remainingPaise) {
        return jsonResponse({
          error: `Requested refund exceeds remaining refundable balance (₹${Math.floor(remainingPaise / 100)}).`
        }, 400, request, env);
      }

      const refRes = await fetch(`https://api.razorpay.com/v1/payments/${encodeURIComponent(paymentId)}/refund`, {
        method: "POST",
        headers: { ...authHdr, "Content-Type": "application/json" },
        body: JSON.stringify({
          amount: requestedPaise,
          notes: {
            app: "Hire Advocate",
            adminUid: authUser.uid,
            adminEmail: authUser.email,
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
        amountInr: Math.round(Number(refData.amount || requestedPaise) / 100),
        mode: cfg.mode
      }, 200, request, env);
    }

    return jsonResponse({ error: "Not found" }, 404, request, env);
  }
};
