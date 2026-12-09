# Espace administrateur amin'ny Cloudflare Workers (GRATUIT, tsy mila Termux)

Ity no ahafahana miditra avy ao amin'ny application (Réglages → Espace administrateur) tsy mila abonnement payant.
Plan **Workers Free** + **KV Free** (tsy mila carte bancaire; fetra: 100 000 requête/andro, 1 000 soratra KV/andro: ampy lavitra).
Mila kaonty Cloudflare maimaim-poana ianao. Tsy nisoratra aho ary tsy nanao azy: ianao no mamoron-kaonty.

## Fametrahana (indray mandeha)
1. Mamorona kaonty maimaim-poana amin'ny cloudflare.com (tsy mila carte).
2. Ao anaty ity lahatahiry ity (mila Node 18+): `npm i -g wrangler` ; `wrangler login`
3. `wrangler kv namespace create JIM_KV` → ampidiro ny `id` ao amin'ny `wrangler.toml`.
4. `node make_secrets.mjs` → manome `ADMIN_PW_HASH`, `TOTP_SECRET`, `SESSION_SECRET`. Ampidiro ny TOTP_SECRET ao amin'ny Aegis/Google Authenticator.
5. Apetraho ny secrets (tsy ao amin'ny rakitra, tsy ao amin'ny APK):
   - `wrangler secret put ADMIN_PW_HASH` / `TOTP_SECRET` / `SESSION_SECRET`
   - `wrangler secret put SA_JSON` ary apetaho ny votoatin'ny service-account.json avy amin'ny Firebase (Project settings → Service accounts → Generate new private key). Fafao avy eo ny rakitra eo an-tanana.
6. `wrangler deploy` → mahazo adiresy `https://jim-admin.<anaranao>.workers.dev`.
7. Ao amin'ny application: Réglages → Espace administrateur → apetraho io adiresy io (https ihany) → midira amin'ny tenimiafina + code 2FA.

## Fiarovana (mitovy amin'ny nataonao tany aloha)
Tenimiafina PBKDF2 + 2FA TOTP (tsy azo averina ny code), fanakanana 15 min aorian'ny diso 5, session HttpOnly/Secure/SameSite=Strict (15 min idle), CSRF, fanamafisana indray mandeha alohan'ny fandefasana, CSP henjana, historique 100 farany ao KV.
Ny APK dia mitahiry ny adiresy ihany; tsy misy clé, tenimiafina na token ao anatiny.
Ny version Python (`../jim_admin.py`) dia mbola azo ampiasaina ho safidy hafa.
