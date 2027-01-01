const JWKS_URL = "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
const TOKEN_AUD = "https://identitytoolkit.googleapis.com/google.identity.identitytoolkit.v1.IdentityToolkit";
const PACKAGE_PATTERN = /^com\\.goat\\.[A-Za-z0-9_.]{1,100}$/;

function decodePart(part) {
  const normalized = part.replace(/-/g, "+").replace(/_/g, "/");
  const padded = normalized + "=".repeat((4 - normalized.length % 4) % 4);
  return Uint8Array.from(atob(padded), c => c.charCodeAt(0));
}
function decodeJson(part) {
  return JSON.parse(new TextDecoder().decode(decodePart(part)));
}
function pemBytes(pem) {
  const body = pem.replace(/-----BEGIN PRIVATE KEY-----|-----END PRIVATE KEY-----|\\s/g, "");
  return Uint8Array.from(atob(body), c => c.charCodeAt(0));
}
function encodePart(value) {
  const bytes = new TextEncoder().encode(typeof value === "string" ? value : JSON.stringify(value));
  let binary = "";
  for (const b of bytes) binary += String.fromCharCode(b);
  return btoa(binary).replace(/=/g, "").replace(/\\+/g, "-").replace(/\\//g, "_");
}
async function verifyFirebaseIdToken(token, projectId) {
  const pieces = token.split(".");
  if (pieces.length !== 3) throw new Error("Invalid Goat Account session token.");
  const header = decodeJson(pieces[0]);
  const claims = decodeJson(pieces[1]);
  if (header.alg !== "RS256" || !header.kid) throw new Error("Unsupported session token.");
  if (claims.aud !== projectId || claims.iss !== `https://securetoken.google.com/${projectId}`) {
    throw new Error("Session belongs to a different Firebase project.");
  }
  const now = Math.floor(Date.now() / 1000);
  if (!claims.sub || claims.sub.length > 128 || claims.exp <= now || claims.iat > now + 60) {
    throw new Error("Goat Account session has expired. Reopen Goat Account and retry.");
  }
  const response = await fetch(JWKS_URL, { cf: { cacheTtl: 3600, cacheEverything: true } });
  if (!response.ok) throw new Error("Could not verify Goat Account session.");
  const jwks = await response.json();
  const jwk = jwks.keys.find(key => key.kid === header.kid);
  if (!jwk) throw new Error("Session signing key was not recognized.");
  const publicKey = await crypto.subtle.importKey("jwk", jwk, {
    name: "RSASSA-PKCS1-v1_5", hash: "SHA-256"
  }, false, ["verify"]);
  const valid = await crypto.subtle.verify(
    "RSASSA-PKCS1-v1_5", publicKey, decodePart(pieces[2]),
    new TextEncoder().encode(`${pieces[0]}.${pieces[1]}`)
  );
  if (!valid) throw new Error("Goat Account session signature is invalid.");
  return claims;
}
async function mintCustomToken(uid, packageName, serviceAccount) {
  const now = Math.floor(Date.now() / 1000);
  const header = encodePart({ alg: "RS256", typ: "JWT" });
  const claims = encodePart({
    iss: serviceAccount.client_email,
    sub: serviceAccount.client_email,
    aud: TOKEN_AUD,
    iat: now,
    exp: now + 3600,
    uid,
    goatSso: true,
    goatApp: packageName
  });
  const unsigned = `${header}.${claims}`;
  const key = await crypto.subtle.importKey(
    "pkcs8", pemBytes(serviceAccount.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["sign"]
  );
  const signature = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(unsigned)
  );
  const bytes = new Uint8Array(signature);
  let binary = "";
  for (const b of bytes) binary += String.fromCharCode(b);
  return `${unsigned}.${btoa(binary).replace(/=/g, "").replace(/\\+/g, "-").replace(/\\//g, "_")}`;
}

export default {
  async fetch(request, env) {
    const cors = {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "POST, OPTIONS",
      "Access-Control-Allow-Headers": "Authorization, Content-Type",
      "Content-Type": "application/json",
      "Cache-Control": "no-store"
    };
    if (request.method === "OPTIONS") return new Response(null, { headers: cors });
    if (request.method !== "POST") return Response.json({ error: "Method not allowed" }, { status: 405, headers: cors });
    try {
      const auth = request.headers.get("Authorization") || "";
      const idToken = auth.startsWith("Bearer ") ? auth.slice(7) : "";
      const body = await request.json();
      const packageName = typeof body.packageName === "string" ? body.packageName.trim() : "";
      if (!idToken || !PACKAGE_PATTERN.test(packageName)) {
        return Response.json({ error: "Invalid SSO request." }, { status: 400, headers: cors });
      }
      const serviceAccount = JSON.parse(env.FIREBASE_SERVICE_ACCOUNT_JSON);
      if (serviceAccount.project_id !== env.FIREBASE_PROJECT_ID) {
        throw new Error("Firebase service-account project mismatch.");
      }
      const claims = await verifyFirebaseIdToken(idToken, env.FIREBASE_PROJECT_ID);
      const customToken = await mintCustomToken(claims.sub, packageName, serviceAccount);
      return Response.json({ ok: true, uid: claims.sub, customToken }, { headers: cors });
    } catch (error) {
      return Response.json(
        { error: error?.message || "Could not create Goat SSO token." },
        { status: 401, headers: cors }
      );
    }
  }
};
