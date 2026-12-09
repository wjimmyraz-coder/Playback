// node make_secrets.mjs   -> mamoaka ADMIN_PW_HASH, TOTP_SECRET, SESSION_SECRET (tsy tehirizina any amin'ny rakitra)
import { webcrypto as c } from "node:crypto";
import readline from "node:readline/promises";
const rl = readline.createInterface({ input: process.stdin, output: process.stdout });
const pw = await rl.question("Tenimiafina (min 12 litera): "); rl.close();
if (pw.length < 12) { console.error("Fohy loatra."); process.exit(1); }
const salt = c.getRandomValues(new Uint8Array(16));
const k = await c.subtle.importKey("raw", new TextEncoder().encode(pw), "PBKDF2", false, ["deriveBits"]);
const h = Buffer.from(await c.subtle.deriveBits({ name: "PBKDF2", hash: "SHA-256", salt, iterations: 100000 }, k, 256)).toString("base64url");
const A = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"; let t = ""; for (const b of c.getRandomValues(new Uint8Array(20))) t += A[b % 32];
console.log("\nADMIN_PW_HASH=" + `100000$${Buffer.from(salt).toString("base64")}$${h}`);
console.log("TOTP_SECRET=" + t + "   (ampidiro ao amin'ny Aegis/Google Authenticator)");
console.log("SESSION_SECRET=" + Buffer.from(c.getRandomValues(new Uint8Array(32))).toString("hex"));
