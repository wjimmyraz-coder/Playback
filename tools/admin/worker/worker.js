// Jim Praise Instru - Espace administrateur (Cloudflare Workers, plan GRATUIT, tsy mila carte bancaire).
// Ny clés rehetra dia "secrets" ao amin'ny Cloudflare, TSY ao amin'ny APK na repo.
// Secrets: SA_JSON, ADMIN_PW_HASH, TOTP_SECRET, SESSION_SECRET.  KV binding: JIM_KV.
const TYPES = { update: "Mise à jour", important: "Important", news: "Nouveauté", admin: "Administration" };
const MAX_TITLE = 120, MAX_BODY = 2000, MAX_URL = 500, IDLE = 900, MAXS = 7200, NONCE_TTL = 300;
const enc = new TextEncoder();
const E = (s) => String(s).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
const b64u = (buf) => btoa(String.fromCharCode(...new Uint8Array(buf))).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
const unb64u = (s) => Uint8Array.from(atob(s.replace(/-/g, "+").replace(/_/g, "/")), (c) => c.charCodeAt(0));
const unb64 = (s) => Uint8Array.from(atob(s), (c) => c.charCodeAt(0));
const now = () => Math.floor(Date.now() / 1000);

async function hmac(secret, data) {
  const k = await crypto.subtle.importKey("raw", enc.encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  return b64u(await crypto.subtle.sign("HMAC", k, enc.encode(data)));
}
const safeEq = (a, b) => { a = enc.encode(a); b = enc.encode(b); let d = a.length ^ b.length; for (let i = 0; i < Math.max(a.length, b.length); i++) d |= (a[i] || 0) ^ (b[i] || 0); return d === 0; };
async function sign(env, obj) { const p = b64u(enc.encode(JSON.stringify(obj))); return p + "." + (await hmac(env.SESSION_SECRET, p)); }
async function verify(env, tok) {
  const [p, m] = (tok || "").split(".");
  if (!p || !m || !safeEq(m, await hmac(env.SESSION_SECRET, p))) return null;
  try { return JSON.parse(new TextDecoder().decode(unb64u(p))); } catch { return null; }
}

// ---- mot de passe (PBKDF2) + TOTP
export async function pbkdf2(pw, salt, iter) {
  const k = await crypto.subtle.importKey("raw", enc.encode(pw), "PBKDF2", false, ["deriveBits"]);
  return b64u(await crypto.subtle.deriveBits({ name: "PBKDF2", hash: "SHA-256", salt, iterations: iter }, k, 256));
}
async function checkPw(pw, rec) { const [it, salt, h] = rec.split("$"); return safeEq(await pbkdf2(pw, unb64(salt), +it), h); }
function b32(s) { const A = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"; let bits = ""; for (const c of s.replace(/=+$/, "")) bits += A.indexOf(c).toString(2).padStart(5, "0"); const o = []; for (let i = 0; i + 8 <= bits.length; i += 8) o.push(parseInt(bits.slice(i, i + 8), 2)); return new Uint8Array(o); }
export async function totpAt(secret, step) {
  const k = await crypto.subtle.importKey("raw", b32(secret), { name: "HMAC", hash: "SHA-1" }, false, ["sign"]);
  const msg = new ArrayBuffer(8); new DataView(msg).setBigUint64(0, BigInt(step));
  const m = new Uint8Array(await crypto.subtle.sign("HMAC", k, msg)); const o = m[19] & 15;
  return String(((m[o] & 127) << 24 | m[o + 1] << 16 | m[o + 2] << 8 | m[o + 3]) % 1000000).padStart(6, "0");
}
async function checkTotp(env, code) {
  code = (code || "").replace(/\s/g, ""); if (!/^\d{6}$/.test(code)) return false;
  const cur = Math.floor(Date.now() / 30000), last = +(await env.JIM_KV.get("totp_last") || 0);
  for (const st of [cur - 1, cur, cur + 1]) {
    if (safeEq(await totpAt(env.TOTP_SECRET, st), code)) { if (st <= last) return false; await env.JIM_KV.put("totp_last", String(st)); return true; }
  }
  return false;
}

// ---- FCM
let tokCache = { t: "", exp: 0 };
async function accessToken(sa) {
  if (tokCache.exp > now() + 60) return tokCache.t;
  const uri = sa.token_uri || "https://oauth2.googleapis.com/token", t = now();
  const head = b64u(enc.encode(JSON.stringify({ alg: "RS256", typ: "JWT" })));
  const claim = b64u(enc.encode(JSON.stringify({ iss: sa.client_email, scope: "https://www.googleapis.com/auth/firebase.messaging", aud: uri, iat: t, exp: t + 3000 })));
  const der = unb64(sa.private_key.replace(/-----[A-Z ]+-----/g, "").replace(/\s/g, ""));
  const key = await crypto.subtle.importKey("pkcs8", der, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["sign"]);
  const sig = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, enc.encode(head + "." + claim));
  const r = await fetch(uri, { method: "POST", headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: "grant_type=" + encodeURIComponent("urn:ietf:params:oauth:grant-type:jwt-bearer") + "&assertion=" + head + "." + claim + "." + b64u(sig) });
  if (!r.ok) throw new Error("token HTTP " + r.status);
  const j = await r.json(); tokCache = { t: j.access_token, exp: t + 3000 }; return j.access_token;
}
async function fcmSend(env, m) {
  try {
    const sa = JSON.parse(env.SA_JSON), tok = await accessToken(sa);
    const r = await fetch(`https://fcm.googleapis.com/v1/projects/${sa.project_id}/messages:send`, {
      method: "POST", headers: { Authorization: "Bearer " + tok, "Content-Type": "application/json" },
      body: JSON.stringify({ message: { topic: "all", data: { id: m.id, type: m.type, title: m.title, body: m.body, url: m.url, ts: String(Date.now()) }, android: { priority: "HIGH", ttl: "604800s" } } }) });
    return r.ok ? [true, "ok"] : [false, "HTTP " + r.status];
  } catch (e) { return [false, "erreur"]; }
}

// ---- validation + HTML
/** @returns {[{type: string, title: string, body: string, url: string, id?: string} | null, string | null]} */
export function validate(f) {
  const type = f.type || "", title = (f.title || "").trim(), body = (f.body || "").trim(), url = (f.url || "").trim();
  if (!TYPES[type]) return [null, "Karazana tsy marina."];
  if (!title || !body) return [null, "Ilaina ny lohateny sy ny hafatra."];
  if (title.length > MAX_TITLE) return [null, "Lohateny lavitra loatra."];
  if (body.length > MAX_BODY) return [null, "Hafatra lava loatra."];
  if (url && !(/^https:\/\/[^\s]+$/.test(url) && url.length > 10 && url.length <= MAX_URL)) return [null, "Ny rohy dia tsy maintsy manomboka amin'ny https://."];
  if (type === "update" && !url) return [null, "Ny mise à jour dia mila rohy fampidinana (https://)."];
  return [{ type, title, body, url }, null];
}
const CSS = ":root{color-scheme:dark light}body{font-family:system-ui,sans-serif;max-width:720px;margin:0 auto;padding:16px;background:#111;color:#eee;line-height:1.45}h1{font-size:1.3rem}h2{font-size:1.05rem;margin-top:28px}label{display:block;margin:12px 0 4px;font-weight:600}input,select,textarea{width:100%;box-sizing:border-box;padding:10px;border-radius:8px;border:1px solid #444;background:#1c1c1c;color:#eee;font:inherit}textarea{min-height:120px}button{padding:11px 18px;border:0;border-radius:8px;background:#7c5cff;color:#fff;font:inherit;font-weight:600;margin-top:16px}button.sec{background:#333}button.danger{background:#d33}.card{background:#1c1c1c;border:1px solid #333;border-radius:10px;padding:12px;margin:10px 0}.err{background:#4a1515;border:1px solid #a33;padding:10px;border-radius:8px}.ok{background:#12351f;border:1px solid #2a7;padding:10px;border-radius:8px}.meta{color:#999;font-size:.85rem}.tag{display:inline-block;padding:1px 8px;border-radius:99px;background:#333;font-size:.8rem}pre{white-space:pre-wrap;word-break:break-word;margin:6px 0 0;font:inherit}";
const page = (title, inner, csrf) => `<!doctype html><html lang="mg"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="robots" content="noindex"><title>${E(title)}</title><style>${CSS}</style></head><body>${csrf ? `<form method="post" action="/logout" style="float:right"><input type="hidden" name="csrf" value="${E(csrf)}"><button class="sec" style="margin:0">Hivoaka</button></form>` : ""}<h1>Jim Praise Instru · Admin</h1>${inner}</body></html>`;
const loginPage = (err = "") => page("Fidirana", `${err ? `<p class="err">${E(err)}</p>` : ""}<form method="post" action="/login" autocomplete="off"><label>Tenimiafina</label><input type="password" name="password" required autocomplete="current-password"><label>Code 2FA (6 isa)</label><input name="totp" inputmode="numeric" required autocomplete="one-time-code"><button>Hiditra</button></form>`);
async function mainPage(env, s, flash = "", f = {}) {
  const hist = JSON.parse((await env.JIM_KV.get("history")) || "[]");
  const opts = Object.entries(TYPES).map(([k, v]) => `<option value="${k}"${(f.type || "news") === k ? " selected" : ""}>${E(v)}</option>`).join("");
  const rows = hist.map((h) => `<div class="card"><span class="tag">${E(TYPES[h.type] || h.type)}</span> <span class="meta">${new Date(h.ts * 1000).toISOString().slice(0, 16).replace("T", " ")} UTC · ${h.ok ? "✅ nalefa" : "❌ tsy lasa (" + E(h.detail) + ")"}</span><b style="display:block;margin-top:6px">${E(h.title)}</b><pre>${E(h.body)}</pre>${h.url ? `<div class="meta">${E(h.url)}</div>` : ""}</div>`).join("") || '<p class="meta">Mbola tsy nisy nalefa.</p>';
  return page("Admin", `${flash}<h2>Hafatra vaovao</h2><form method="post" action="/preview"><input type="hidden" name="csrf" value="${E(s.csrf)}"><label>Karazana</label><select name="type">${opts}</select><label>Lohateny (max ${MAX_TITLE})</label><input name="title" maxlength="${MAX_TITLE}" required value="${E(f.title || "")}"><label>Hafatra (max ${MAX_BODY})</label><textarea name="body" maxlength="${MAX_BODY}" required>${E(f.body || "")}</textarea><label>Rohy https:// (ilaina amin'ny mise à jour)</label><input name="url" type="url" maxlength="${MAX_URL}" value="${E(f.url || "")}" placeholder="https://..."><button>Jereo alohan'ny fandefasana</button></form><h2>Historique (${hist.length})</h2>${rows}`, s.csrf);
}
const confirmPage = (s, m, nonce) => page("Fanamafisana", `<h2>Hamafiso ny fandefasana</h2><p>Ho alefa amin'ny <b>mpampiasa rehetra</b> nanaiky handray notification.</p><div class="card"><span class="tag">${E(TYPES[m.type])}</span><b style="display:block;margin-top:6px">${E(m.title)}</b><pre>${E(m.body)}</pre><div class="meta">${E(m.url)}</div></div><form method="post" action="/send"><input type="hidden" name="csrf" value="${E(s.csrf)}"><input type="hidden" name="nonce" value="${E(nonce)}"><button class="danger">Eny, alefaso</button></form><form method="post" action="/back"><input type="hidden" name="csrf" value="${E(s.csrf)}"><input type="hidden" name="nonce" value="${E(nonce)}"><button class="sec">Hamafa / hanitsy</button></form>`, s.csrf);

const HDR = { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store", "X-Frame-Options": "DENY", "X-Content-Type-Options": "nosniff", "Referrer-Policy": "no-referrer", "Strict-Transport-Security": "max-age=31536000", "Content-Security-Policy": "default-src 'none'; style-src 'unsafe-inline'; form-action 'self'; base-uri 'none'; frame-ancestors 'none'" };
const html = (b, code = 200, extra = {}) => new Response(b, { status: code, headers: { ...HDR, ...extra } });
const cookie = (v, age) => `jimsid=${v}; Path=/; HttpOnly; Secure; SameSite=Strict; Max-Age=${age}`;

export default {
  async fetch(req, env) {
    const url = new URL(req.url);
    if (req.method === "GET") return url.pathname === "/" ? await this.home(req, env) : html(page("404", "<p>Tsy hita.</p>"), 404);
    if (req.method !== "POST") return html("", 405);
    const origin = req.headers.get("Origin");
    if (origin && origin !== url.origin) return html(page("Lavina", '<p class="err">Origin tsy mety.</p>'), 403);
    const raw = await req.text(); if (raw.length > 20000) return html("", 413);
    const f = Object.fromEntries(new URLSearchParams(raw));
    if (url.pathname === "/login") return this.login(env, f);
    const s = await this.session(req, env);
    if (!s) return html(loginPage("Natory ny session. Midira indray."), 401);
    if (!safeEq(f.csrf || "", s.csrf)) return html(page("Lavina", '<p class="err">CSRF tsy mety.</p>'), 403);
    switch (url.pathname) {
      case "/logout": return new Response(null, { status: 303, headers: { Location: "/", "Set-Cookie": cookie("", 0) } });
      case "/preview": {
        const [m, err] = validate(f); if (err) return html(await mainPage(env, s, `<p class="err">${E(err)}</p>`, f), 400);
        m.id = crypto.randomUUID().replace(/-/g, "");
        return html(confirmPage(s, m, await sign(env, { m, sid: s.id, exp: now() + NONCE_TTL, n: m.id })));
      }
      case "/back": { const n = await verify(env, f.nonce); return html(await mainPage(env, s, "", n ? n.m : {})); }
      case "/send": {
        const n = await verify(env, f.nonce);
        if (!n || n.sid !== s.id || n.exp < now() || (await env.JIM_KV.get("used_" + n.n))) return html(await mainPage(env, s, '<p class="err">Fanamafisana lany daty na efa nampiasaina. Averina.</p>'), 400);
        await env.JIM_KV.put("used_" + n.n, "1", { expirationTtl: 3600 });  // mandeha indray mandeha ihany
        const [ok, detail] = await fcmSend(env, n.m);
        const hist = JSON.parse((await env.JIM_KV.get("history")) || "[]");
        hist.unshift({ ts: now(), ...n.m, ok, detail }); await env.JIM_KV.put("history", JSON.stringify(hist.slice(0, 100)));
        return html(await mainPage(env, s, ok ? '<p class="ok">Nalefa tany amin\'ny mpampiasa rehetra.</p>' : `<p class="err">Tsy lasa: ${E(detail)}.</p>`), ok ? 200 : 502);
      }
    }
    return html(page("404", "<p>Tsy hita.</p>"), 404);
  },
  async session(req, env) {
    const m = /(?:^|;\s*)jimsid=([^;]+)/.exec(req.headers.get("Cookie") || ""); const s = m && (await verify(env, m[1]));
    return s && now() - s.iat < MAXS && now() - s.last < IDLE ? s : null;
  },
  async home(req, env) {
    const s = await this.session(req, env); if (!s) return html(loginPage());
    return html(await mainPage(env, s), 200, { "Set-Cookie": cookie(await sign(env, { ...s, last: now() }), MAXS) });  // idle timeout glissant
  },
  async login(env, f) {
    const fails = +(await env.JIM_KV.get("fails") || 0);
    if (fails >= 5) return html(loginPage("Fanandramana be loatra. Andraso 15 minitra."), 429);
    const a = await checkPw(f.password || "", env.ADMIN_PW_HASH), b = await checkTotp(env, f.totp);
    if (!(a && b)) { await env.JIM_KV.put("fails", String(fails + 1), { expirationTtl: 900 }); return html(loginPage("Tsy mety ny tenimiafina na ny code."), 401); }
    await env.JIM_KV.delete("fails");
    const t = now(), tok = await sign(env, { id: crypto.randomUUID(), csrf: b64u(crypto.getRandomValues(new Uint8Array(18))), iat: t, last: t });
    return new Response(null, { status: 303, headers: { Location: "/", "Set-Cookie": cookie(tok, MAXS) } });
  },
};
