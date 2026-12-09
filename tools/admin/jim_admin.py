#!/usr/bin/env python3
"""
Jim Praise Instru - Espace administrateur sécurisé (backend + web UI).

* Stdlib ihany + `openssl` (tsy mila pip install, tsy service payant).
* Ny service-account.json (clé secrète Firebase) dia mijanona ao amin'ny serveur-nao ihany
  (~/.jim_admin/), TSY ao amin'ny APK, TSY ao amin'ny repo.
* Izaho irery: tenimiafina (scrypt) + code 2FA TOTP + session cookie HttpOnly + CSRF
  + fanakanana fanandramana be loatra + fanamafisana alohan'ny fandefasana.

Baiko:
  python3 jim_admin.py setup     # fanomanana voalohany (tenimiafina + 2FA)
  python3 jim_admin.py run       # mandefa ny serveur (127.0.0.1:8787)
  python3 jim_admin.py passwd    # manova tenimiafina
"""
import base64, hashlib, hmac, html, json, os, secrets, struct, subprocess, sys, tempfile
import threading, time, urllib.error, urllib.parse, urllib.request, uuid, getpass
from http import cookies
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

DIR = os.environ.get("JIM_ADMIN_DIR", os.path.expanduser("~/.jim_admin"))
CONF = os.path.join(DIR, "admin.json")
KEY = os.environ.get("JIM_FCM_KEY", os.path.join(DIR, "service-account.json"))
HISTORY = os.path.join(DIR, "history.jsonl")
HOST = os.environ.get("JIM_ADMIN_HOST", "127.0.0.1")
PORT = int(os.environ.get("JIM_ADMIN_PORT", "8787"))
# Mametraha "1" raha atao ao ambadiky HTTPS (reverse proxy / tunnel) -> cookie Secure
HTTPS = os.environ.get("JIM_ADMIN_HTTPS", "") == "1"
# Hampiasaina amin'ny test ihany
TOKEN_URL_OVERRIDE = os.environ.get("JIM_TEST_TOKEN_URL", "")
FCM_URL_OVERRIDE = os.environ.get("JIM_TEST_FCM_URL", "")

TOPIC = "all"
TYPES = {"update": "Mise à jour", "important": "Important", "news": "Nouveauté", "admin": "Administration"}
MAX_TITLE, MAX_BODY, MAX_URL = 120, 2000, 500
IDLE_S, MAX_SESSION_S = 15 * 60, 2 * 60 * 60
NONCE_TTL = 5 * 60

_lock = threading.Lock()
sessions = {}   # sid -> dict(csrf, created, last)
nonces = {}     # nonce -> dict(sid, msg, exp)
fails = []      # timestamps of failed logins (global: izaho irery ihany no mpampiasa)


# ----------------------------------------------------------------- config / crypto
def load_conf():
    with open(CONF) as f:
        return json.load(f)


def write_private(path, text):
    os.makedirs(os.path.dirname(path), mode=0o700, exist_ok=True)
    fd = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
    with os.fdopen(fd, "w") as f:
        f.write(text)


def hash_pw(pw, salt=None):
    salt = salt or secrets.token_bytes(16)
    h = hashlib.scrypt(pw.encode(), salt=salt, n=2**15, r=8, p=1, maxmem=64 * 1024 * 1024, dklen=32)
    return {"salt": base64.b64encode(salt).decode(), "hash": base64.b64encode(h).decode()}


def check_pw(pw, rec):
    h = hash_pw(pw, base64.b64decode(rec["salt"]))["hash"]
    return hmac.compare_digest(h, rec["hash"])


def totp_at(secret_b32, step):
    key = base64.b32decode(secret_b32)
    mac = hmac.new(key, struct.pack(">Q", step), hashlib.sha1).digest()
    o = mac[-1] & 15
    return "%06d" % ((struct.unpack(">I", mac[o:o + 4])[0] & 0x7FFFFFFF) % 1000000)


def check_totp(secret_b32, code, conf):
    code = (code or "").strip().replace(" ", "")
    if not (code.isdigit() and len(code) == 6):
        return False
    now = int(time.time() // 30)
    for st in (now - 1, now, now + 1):
        if hmac.compare_digest(totp_at(secret_b32, st), code):
            if st <= conf.get("last_totp_step", 0):   # tsy azo averina ny code iray ihany
                return False
            conf["last_totp_step"] = st
            write_private(CONF, json.dumps(conf, indent=2))
            return True
    return False


# ----------------------------------------------------------------- FCM
def b64u(b):
    return base64.urlsafe_b64encode(b).rstrip(b"=").decode()


def access_token(sa):
    now = int(time.time())
    token_uri = TOKEN_URL_OVERRIDE or sa.get("token_uri", "https://oauth2.googleapis.com/token")
    head = b64u(json.dumps({"alg": "RS256", "typ": "JWT"}).encode())
    claim = b64u(json.dumps({
        "iss": sa["client_email"], "scope": "https://www.googleapis.com/auth/firebase.messaging",
        "aud": token_uri, "iat": now, "exp": now + 3000}).encode())
    signing_input = f"{head}.{claim}".encode()
    with tempfile.TemporaryDirectory() as td:
        kp = os.path.join(td, "k.pem")
        write_private(kp, sa["private_key"])
        sig = subprocess.run(["openssl", "dgst", "-sha256", "-sign", kp], input=signing_input,
                             capture_output=True, check=True, timeout=20).stdout
    body = urllib.parse.urlencode({
        "grant_type": "urn:ietf:params:oauth:grant-type:jwt-bearer",
        "assertion": f"{head}.{claim}.{b64u(sig)}"}).encode()
    with urllib.request.urlopen(urllib.request.Request(token_uri, data=body), timeout=30) as r:
        return json.load(r)["access_token"]


def fcm_send(msg):
    with open(KEY) as f:
        sa = json.load(f)
    tok = access_token(sa)
    url = FCM_URL_OVERRIDE or f"https://fcm.googleapis.com/v1/projects/{sa['project_id']}/messages:send"
    payload = {"message": {
        "topic": TOPIC,
        "data": {"id": msg["id"], "type": msg["type"], "title": msg["title"], "body": msg["body"],
                 "url": msg["url"], "ts": str(int(time.time() * 1000))},
        "android": {"priority": "HIGH", "ttl": "604800s"}}}
    req = urllib.request.Request(url, data=json.dumps(payload).encode(), headers={
        "Authorization": f"Bearer {tok}", "Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            return True, json.load(r).get("name", "ok")
    except urllib.error.HTTPError as e:
        return False, f"HTTP {e.code}"
    except Exception as e:  # noqa
        return False, type(e).__name__


def log_history(entry):
    with _lock:
        fd = os.open(HISTORY, os.O_WRONLY | os.O_CREAT | os.O_APPEND, 0o600)
        with os.fdopen(fd, "a") as f:
            f.write(json.dumps(entry, ensure_ascii=False) + "\n")


def read_history(limit=100):
    try:
        with open(HISTORY) as f:
            rows = [json.loads(l) for l in f if l.strip()]
    except FileNotFoundError:
        return []
    return rows[::-1][:limit]


# ----------------------------------------------------------------- validation
def validate(form):
    t = form.get("type", "")
    title = form.get("title", "").strip()
    body = form.get("body", "").strip()
    url = form.get("url", "").strip()
    if t not in TYPES:
        return None, "Karazana tsy marina."
    if not title or not body:
        return None, "Ilaina ny lohateny sy ny hafatra."
    if len(title) > MAX_TITLE:
        return None, f"Lohateny lavitra loatra (max {MAX_TITLE})."
    if len(body) > MAX_BODY:
        return None, f"Hafatra lava loatra (max {MAX_BODY})."
    if url and not (url.startswith("https://") and len(url) <= MAX_URL and " " not in url and len(url) > 10):
        return None, "Ny rohy dia tsy maintsy manomboka amin'ny https:// (tsy misy elanelana)."
    if t == "update" and not url:
        return None, "Ny annonce de mise à jour dia mila rohy fampidinana (https://)."
    return {"type": t, "title": title, "body": body, "url": url}, None


# ----------------------------------------------------------------- HTML
CSS = """
:root{color-scheme:dark light}
body{font-family:system-ui,sans-serif;max-width:720px;margin:0 auto;padding:16px;background:#111;color:#eee;line-height:1.45}
h1{font-size:1.3rem}h2{font-size:1.05rem;margin-top:28px}
label{display:block;margin:12px 0 4px;font-weight:600}
input,select,textarea{width:100%;box-sizing:border-box;padding:10px;border-radius:8px;border:1px solid #444;background:#1c1c1c;color:#eee;font:inherit}
textarea{min-height:120px}
button{padding:11px 18px;border:0;border-radius:8px;background:#7c5cff;color:#fff;font:inherit;font-weight:600;margin-top:16px;cursor:pointer}
button.sec{background:#333}button.danger{background:#d33}
.card{background:#1c1c1c;border:1px solid #333;border-radius:10px;padding:12px;margin:10px 0}
.err{background:#4a1515;border:1px solid #a33;padding:10px;border-radius:8px}
.ok{background:#12351f;border:1px solid #2a7;padding:10px;border-radius:8px}
.meta{color:#999;font-size:.85rem}.tag{display:inline-block;padding:1px 8px;border-radius:99px;background:#333;font-size:.8rem}
pre{white-space:pre-wrap;word-break:break-word;margin:6px 0 0;font:inherit}
.row{display:flex;gap:10px}.row>*{flex:1}
"""
E = html.escape


def page(title, inner, csrf=None, logged=False):
    top = ""
    if logged:
        top = (f'<form method="post" action="/logout" style="float:right"><input type="hidden" name="csrf" value="{E(csrf)}">'
               f'<button class="sec" style="margin:0">Hivoaka</button></form>')
    return (f"<!doctype html><html lang='mg'><head><meta charset='utf-8'>"
            f"<meta name='viewport' content='width=device-width,initial-scale=1'><meta name='robots' content='noindex'>"
            f"<title>{E(title)}</title><style>{CSS}</style></head><body>{top}<h1>Jim Praise Instru · Admin</h1>{inner}</body></html>")


def login_page(err=""):
    e = f'<p class="err">{E(err)}</p>' if err else ""
    return page("Fidirana", f"""{e}<form method="post" action="/login" autocomplete="off">
<label>Tenimiafina</label><input type="password" name="password" required autofocus autocomplete="current-password">
<label>Code 2FA (6 isa)</label><input name="totp" inputmode="numeric" pattern="[0-9 ]{{6,7}}" required autocomplete="one-time-code">
<button>Hiditra</button></form>""")


def main_page(s, flash="", form=None):
    form = form or {}
    opts = "".join(f'<option value="{k}"{" selected" if form.get("type", "news") == k else ""}>{E(v)}</option>' for k, v in TYPES.items())
    rows = ""
    for h in read_history():
        st = "✅ nalefa" if h.get("ok") else f"❌ tsy lasa ({E(str(h.get('detail', '')))})"
        when = time.strftime("%d/%m/%Y %H:%M", time.localtime(h.get("ts", 0)))
        u = f'<div class="meta">{E(h["url"])}</div>' if h.get("url") else ""
        rows += (f'<div class="card"><span class="tag">{E(TYPES.get(h.get("type"), h.get("type", "")))}</span> '
                 f'<span class="meta">{when} · {st}</span><b style="display:block;margin-top:6px">{E(h.get("title", ""))}</b>'
                 f'<pre>{E(h.get("body", ""))}</pre>{u}</div>')
    rows = rows or '<p class="meta">Mbola tsy nisy nalefa.</p>'
    return page("Admin", f"""{flash}
<h2>Hafatra vaovao</h2>
<form method="post" action="/preview"><input type="hidden" name="csrf" value="{E(s['csrf'])}">
<label>Karazana</label><select name="type">{opts}</select>
<label>Lohateny (max {MAX_TITLE})</label><input name="title" maxlength="{MAX_TITLE}" required value="{E(form.get('title', ''))}">
<label>Hafatra (max {MAX_BODY})</label><textarea name="body" maxlength="{MAX_BODY}" required>{E(form.get('body', ''))}</textarea>
<label>Rohy https:// (ilaina amin'ny mise à jour)</label><input name="url" type="url" maxlength="{MAX_URL}" value="{E(form.get('url', ''))}" placeholder="https://...">
<button>Jereo alohan'ny fandefasana</button></form>
<h2>Historique ({len(read_history())})</h2>{rows}""", s["csrf"], True)


def confirm_page(s, msg, nonce):
    return page("Fanamafisana", f"""<h2>Hamafiso ny fandefasana</h2>
<p>Ho alefa amin'ny <b>mpampiasa rehetra</b> nanaiky handray notification.</p>
<div class="card"><span class="tag">{E(TYPES[msg['type']])}</span><b style="display:block;margin-top:6px">{E(msg['title'])}</b>
<pre>{E(msg['body'])}</pre><div class="meta">{E(msg['url'])}</div></div>
<form method="post" action="/send"><input type="hidden" name="csrf" value="{E(s['csrf'])}">
<input type="hidden" name="nonce" value="{E(nonce)}">
<div class="row"><button class="danger">Eny, alefaso</button></div></form>
<form method="post" action="/back"><input type="hidden" name="csrf" value="{E(s['csrf'])}">
<input type="hidden" name="nonce" value="{E(nonce)}"><button class="sec">Hamafa / hanitsy</button></form>""", s["csrf"], True)


# ----------------------------------------------------------------- HTTP
class H(BaseHTTPRequestHandler):
    server_version = "JimAdmin"
    sys_version = ""

    def log_message(self, *a):  # tsy manoratra datiny/IP na votoaty
        pass

    # --- helpers
    def send_html(self, body, code=200, cookie=None):
        b = body.encode()
        self.send_response(code)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(b)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Frame-Options", "DENY")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("Referrer-Policy", "no-referrer")
        self.send_header("Content-Security-Policy",
                         "default-src 'none'; style-src 'unsafe-inline'; form-action 'self'; base-uri 'none'; frame-ancestors 'none'")
        if HTTPS:
            self.send_header("Strict-Transport-Security", "max-age=31536000")
        if cookie:
            self.send_header("Set-Cookie", cookie)
        self.end_headers()
        self.wfile.write(b)

    def redirect(self, to, cookie=None):
        self.send_response(303)
        self.send_header("Location", to)
        self.send_header("Content-Length", "0")
        if cookie:
            self.send_header("Set-Cookie", cookie)
        self.end_headers()

    def cookie_str(self, sid, max_age):
        return f"jimsid={sid}; Path=/; HttpOnly; SameSite=Strict; Max-Age={max_age}" + ("; Secure" if HTTPS else "")

    def session(self):
        c = cookies.SimpleCookie(self.headers.get("Cookie", ""))
        sid = c["jimsid"].value if "jimsid" in c else ""
        now = time.time()
        with _lock:
            for k in [k for k, v in sessions.items() if now - v["last"] > IDLE_S or now - v["created"] > MAX_SESSION_S]:
                del sessions[k]
            s = sessions.get(sid)
            if s:
                s["last"] = now
                s["sid"] = sid
            return s

    def form(self):
        n = int(self.headers.get("Content-Length", "0") or 0)
        if n > 20000:
            return {}
        raw = self.rfile.read(n).decode("utf-8", "replace")
        return {k: v[0] for k, v in urllib.parse.parse_qs(raw, keep_blank_values=True).items()}

    def same_origin(self):
        o = self.headers.get("Origin")
        if o is None:
            return True  # navigateur sasany tsy mandefa Origin amin'ny form same-origin; CSRF token no miaro
        return urllib.parse.urlparse(o).netloc == self.headers.get("Host", "")

    # --- routes
    def do_GET(self):
        s = self.session()
        if self.path == "/":
            return self.send_html(main_page(s)) if s else self.send_html(login_page())
        if self.path == "/login":
            return self.redirect("/")
        self.send_html(page("404", "<p>Tsy hita.</p>"), 404)

    def do_POST(self):
        if not self.same_origin():
            return self.send_html(page("Lavina", "<p class='err'>Origin tsy mety.</p>"), 403)
        f = self.form()
        if self.path == "/login":
            return self.login(f)
        s = self.session()
        if not s:
            return self.send_html(login_page("Natory ny session. Midira indray."), 401)
        if not hmac.compare_digest(f.get("csrf", ""), s["csrf"]):
            return self.send_html(page("Lavina", "<p class='err'>CSRF tsy mety.</p>"), 403)
        if self.path == "/logout":
            with _lock:
                sessions.pop(s["sid"], None)
            return self.redirect("/", self.cookie_str("", 0))
        if self.path == "/preview":
            msg, err = validate(f)
            if err:
                return self.send_html(main_page(s, f'<p class="err">{E(err)}</p>', f), 400)
            nonce = secrets.token_urlsafe(24)
            msg["id"] = uuid.uuid4().hex
            with _lock:
                for k in [k for k, v in nonces.items() if v["exp"] < time.time()]:
                    del nonces[k]
                nonces[nonce] = {"sid": s["sid"], "msg": msg, "exp": time.time() + NONCE_TTL}
            return self.send_html(confirm_page(s, msg, nonce))
        if self.path == "/back":
            with _lock:
                n = nonces.pop(f.get("nonce", ""), None)
            return self.send_html(main_page(s, form=n["msg"] if n else None))
        if self.path == "/send":
            with _lock:  # nonce mampiasa indray mandeha = tsy misy fandefasana indroa
                n = nonces.pop(f.get("nonce", ""), None)
            if not n or n["sid"] != s["sid"] or n["exp"] < time.time():
                return self.send_html(main_page(s, '<p class="err">Fanamafisana lany daty na efa nampiasaina. Averina.</p>'), 400)
            msg = n["msg"]
            ok, detail = fcm_send(msg)
            log_history({"ts": int(time.time()), "id": msg["id"], "type": msg["type"], "title": msg["title"],
                         "body": msg["body"], "url": msg["url"], "ok": ok, "detail": detail})
            flash = ('<p class="ok">Nalefa tany amin\'ny mpampiasa rehetra.</p>' if ok
                     else f'<p class="err">Tsy lasa: {E(detail)}. Jereo ny service-account.json.</p>')
            return self.send_html(main_page(s, flash), 200 if ok else 502)
        self.send_html(page("404", "<p>Tsy hita.</p>"), 404)

    def login(self, f):
        now = time.time()
        with _lock:
            fails[:] = [t for t in fails if now - t < 900]
            locked = len(fails) >= 5
        if locked:
            return self.send_html(login_page("Fanandramana be loatra. Andraso 15 minitra."), 429)
        conf = load_conf()
        ok = check_pw(f.get("password", ""), conf["password"])
        ok = check_totp(conf["totp_secret"], f.get("totp", ""), conf) and ok  # hanao ny roa foana
        if not ok:
            with _lock:
                fails.append(now)
            time.sleep(1.0)
            return self.send_html(login_page("Tsy mety ny tenimiafina na ny code."), 401)
        sid = secrets.token_urlsafe(32)
        with _lock:
            fails.clear()
            sessions[sid] = {"csrf": secrets.token_urlsafe(24), "created": now, "last": now}
        self.redirect("/", self.cookie_str(sid, MAX_SESSION_S))


# ----------------------------------------------------------------- CLI
def cmd_setup(change_pw_only=False):
    os.makedirs(DIR, mode=0o700, exist_ok=True)
    conf = load_conf() if change_pw_only and os.path.exists(CONF) else {}
    if not change_pw_only and os.path.exists(CONF):
        sys.exit(f"Efa misy ny {CONF}. Fafao izany raha te hanomboka indray, na ampiasao 'passwd'.")
    pw = getpass.getpass("Tenimiafina vaovao (min 12 litera): ")
    if len(pw) < 12 or pw != getpass.getpass("Avereno: "):
        sys.exit("Tsy mety (fohy loatra na tsy mitovy).")
    conf["password"] = hash_pw(pw)
    if "totp_secret" not in conf:
        conf["totp_secret"] = base64.b32encode(secrets.token_bytes(20)).decode()
        uri = f"otpauth://totp/JimPraiseAdmin?secret={conf['totp_secret']}&issuer=JimPraise"
        print("\nAmpio ao amin'ny Google Authenticator / Aegis / FreeOTP (scan na soraty):")
        print("  Secret:", conf["totp_secret"])
        print("  URI   :", uri)
    write_private(CONF, json.dumps(conf, indent=2))
    print(f"\nVita. Apetraho ny service-account.json ao amin'ny {KEY} (chmod 600), dia 'python3 jim_admin.py run'.")


def cmd_run():
    if not os.path.exists(CONF):
        sys.exit("Alefaso aloha: python3 jim_admin.py setup")
    if not os.path.exists(KEY):
        print(f"! Tsy hita ny {KEY}: tsy afaka mandefa mandra-pametrahana azy.", file=sys.stderr)
    if HOST not in ("127.0.0.1", "localhost", "::1") and not HTTPS:
        sys.exit("Aza alefa amin'ny tamba-jotra tsy HTTPS. Ampiasao 127.0.0.1 + proxy HTTPS (JIM_ADMIN_HTTPS=1).")
    print(f"Espace administrateur: http://{HOST}:{PORT}")
    ThreadingHTTPServer((HOST, PORT), H).serve_forever()


if __name__ == "__main__":
    c = sys.argv[1] if len(sys.argv) > 1 else "run"
    {"setup": cmd_setup, "passwd": lambda: cmd_setup(True), "run": cmd_run}.get(c, lambda: sys.exit(__doc__))()
