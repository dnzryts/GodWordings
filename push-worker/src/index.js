// GodWordings push sender: a free Cloudflare Worker that sends Firebase Cloud Messaging (FCM) pushes.
//
// The app calls POST /notify with the person's Firebase ID token and the path of something it just saved
// (an announcement, chat message, prayer request, call…). The Worker reads that document from Firestore
// *using the sender's own token*, so Firestore's security rules prove the sender belongs to the church.
// The notification text comes from the saved document itself, never from the request, so nobody can push
// made-up messages. Encrypted messages stay unreadable: their push only says "🔒 New message".
//
// Secrets / variables (set by the deploy workflow):
//   FIREBASE_SERVICE_ACCOUNT  the Firebase service-account JSON (secret)
//   FIREBASE_PROJECT_ID       e.g. godwordings-e09ef

import { plan } from "./plan.js";

const FS = (pid) => `https://firestore.googleapis.com/v1/projects/${pid}/databases/(default)/documents`;

export default {
  async fetch(req, env) {
    const url = new URL(req.url);
    // The web app calls this from the browser. Safe to allow any site: every call must carry a
    // Firebase sign-in token, and the Worker only reads what that person may read.
    if (req.method === "OPTIONS") return new Response(null, { status: 204, headers: CORS });
    if (req.method === "GET" && url.pathname === "/") return json({ ok: true, service: "godwordings-push" });
    if (req.method !== "POST" || url.pathname !== "/notify") return json({ error: "not found" }, 404);

    const idToken = (req.headers.get("Authorization") || "").replace(/^Bearer\s+/i, "");
    const uid = uidOf(idToken);
    if (!uid) return json({ error: "sign in first" }, 401);
    let body;
    try { body = await req.json(); } catch { return json({ error: "bad body" }, 400); }

    const pid = env.FIREBASE_PROJECT_ID;
    const firestore = makeFirestore(FS(pid), idToken);
    let result;
    try {
      result = await plan({ kind: String(body.kind || ""), path: String(body.path || ""), uid, firestore, now: Date.now() });
    } catch (e) {
      return json({ error: String(e.message || e) }, e.status || 500);
    }
    if (!result) return json({ sent: 0 });

    const access = await accessToken(env);
    const sends = [];
    for (const topic of result.topics) sends.push(sendFcm(pid, access, { topic }, result.data, result.urgent));
    for (const token of result.tokens) sends.push(sendFcm(pid, access, { token }, result.data, result.urgent));
    const out = await Promise.all(sends);
    return json({ sent: out.filter(Boolean).length, of: out.length });
  },
};

const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "POST, GET, OPTIONS",
  "Access-Control-Allow-Headers": "Authorization, Content-Type",
  "Access-Control-Max-Age": "86400",
};

function json(o, status = 200) {
  return new Response(JSON.stringify(o), { status, headers: { "content-type": "application/json", ...CORS } });
}

/** The Firebase uid inside an ID token. Not verified here: Firestore verifies the token on every read we make with it. */
function uidOf(token) {
  try {
    const p = token.split(".")[1];
    const claims = JSON.parse(atob(p.replace(/-/g, "+").replace(/_/g, "/")));
    return typeof claims.user_id === "string" ? claims.user_id : (typeof claims.sub === "string" ? claims.sub : null);
  } catch { return null; }
}

/** Firestore REST reads made as the signed-in sender. */
function makeFirestore(base, idToken) {
  const headers = { Authorization: `Bearer ${idToken}` };
  return {
    async get(path) {
      const r = await fetch(`${base}/${path}`, { headers });
      if (r.status === 404) return null;
      if (!r.ok) { const e = new Error(`firestore ${r.status}`); e.status = r.status === 403 ? 403 : 502; throw e; }
      return decodeDoc(await r.json());
    },
    async list(path, pageSize = 300) {
      const r = await fetch(`${base}/${path}?pageSize=${pageSize}`, { headers });
      if (!r.ok) { const e = new Error(`firestore ${r.status}`); e.status = r.status === 403 ? 403 : 502; throw e; }
      const j = await r.json();
      return (j.documents || []).map(decodeDoc);
    },
  };
}

function decodeDoc(d) {
  const out = { _id: d.name.split("/").pop() };
  for (const [k, v] of Object.entries(d.fields || {})) out[k] = decodeValue(v);
  return out;
}

function decodeValue(v) {
  if ("stringValue" in v) return v.stringValue;
  if ("booleanValue" in v) return v.booleanValue;
  if ("integerValue" in v) return Number(v.integerValue);
  if ("doubleValue" in v) return v.doubleValue;
  if ("timestampValue" in v) return Date.parse(v.timestampValue);
  if ("nullValue" in v) return null;
  if ("arrayValue" in v) return (v.arrayValue.values || []).map(decodeValue);
  if ("mapValue" in v) { const o = {}; for (const [k, x] of Object.entries(v.mapValue.fields || {})) o[k] = decodeValue(x); return o; }
  return null;
}

// ---------------------------------------------------------------- Google access token (service account → OAuth)

let cached = { token: "", until: 0 };

async function accessToken(env) {
  if (cached.token && Date.now() < cached.until) return cached.token;
  const sa = JSON.parse(env.FIREBASE_SERVICE_ACCOUNT);
  const now = Math.floor(Date.now() / 1000);
  const header = b64url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claims = b64url(JSON.stringify({
    iss: sa.client_email, scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: "https://oauth2.googleapis.com/token", iat: now, exp: now + 3600,
  }));
  const key = await crypto.subtle.importKey("pkcs8", pemToDer(sa.private_key), { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["sign"]);
  const sig = new Uint8Array(await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(`${header}.${claims}`)));
  const jwt = `${header}.${claims}.${b64url(sig)}`;
  const r = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST", headers: { "content-type": "application/x-www-form-urlencoded" },
    body: `grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Ajwt-bearer&assertion=${jwt}`,
  });
  const j = await r.json();
  if (!j.access_token) throw new Error("google auth failed");
  cached = { token: j.access_token, until: Date.now() + 50 * 60 * 1000 };
  return cached.token;
}

function b64url(data) {
  const bytes = typeof data === "string" ? new TextEncoder().encode(data) : data;
  let s = ""; for (const b of bytes) s += String.fromCharCode(b);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function pemToDer(pem) {
  const b = atob(pem.replace(/-----[^-]+-----/g, "").replace(/\s+/g, ""));
  const out = new Uint8Array(b.length); for (let i = 0; i < b.length; i++) out[i] = b.charCodeAt(i);
  return out.buffer;
}

// ---------------------------------------------------------------- FCM

async function sendFcm(pid, access, target, data, urgent) {
  const message = {
    ...target,
    data,
    android: { priority: "HIGH", ttl: urgent ? "60s" : "86400s" },
  };
  const r = await fetch(`https://fcm.googleapis.com/v1/projects/${pid}/messages:send`, {
    method: "POST",
    headers: { Authorization: `Bearer ${access}`, "content-type": "application/json" },
    body: JSON.stringify({ message }),
  });
  return r.ok;
}
