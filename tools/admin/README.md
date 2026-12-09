# Espace administrateur Jim Praise Instru

Tranonkala web (tsy mila pip, tsy mila service payant) hanoratana sy handefasana notification amin'ny mpampiasa rehetra amin'ny alalan'ny Firebase Cloud Messaging (topic `all`).
Tsy misy fiovana ao amin'ny APK: ny rubrique Notifications, ny design ary ny fonctionnalités efa misy dia mijanona toy ny teo.

## Fiarovana
- Tenimiafina (scrypt) + code 2FA TOTP; fanakanana 15 min aorian'ny fanandramana diso 5.
- Session cookie HttpOnly/SameSite=Strict, mifarana aorian'ny 15 min tsy fihetsiketsehana (2 ora max).
- Token CSRF + fanamarinana Origin; pejy fanamafisana (nonce 1 fampiasana, lany daty 5 min) alohan'ny fandefasana.
- CSP henjana, tsy misy JavaScript; ny votoaty rehetra dia escape-na.
- `service-account.json` sy `admin.json` dia ao `~/.jim_admin/` (chmod 600), TSY ao amin'ny APK na repo.
- Mihaino `127.0.0.1` ihany. Tsy mety hiakatra amin'ny tamba-jotra raha tsy HTTPS (`JIM_ADMIN_HTTPS=1` ao ambadiky proxy HTTPS).

## Fametrahana
1. Firebase Console → Project settings → Service accounts → Generate new private key → apetraho ao `~/.jim_admin/service-account.json` (`chmod 600`).
2. `python3 jim_admin.py setup` → mametra tenimiafina (≥12 litera) ary mamoaka secret 2FA (ampidiro ao amin'ny Aegis/Google Authenticator).
3. `python3 jim_admin.py run` → sokafy http://127.0.0.1:8787
4. Mila `python3` sy `openssl` (efa misy ao amin'ny Termux: `pkg install python openssl`).

## Fampiasana
Hafatra → karazana (Mise à jour / Important / Nouveauté / Administration) → lohateny → hafatra → rohy https → "Jereo" → "Eny, alefaso".
Ny "Mise à jour" dia mila rohy fampidinana. Ny historique dia tazonina ao `~/.jim_admin/history.jsonl` ary aseho eo ambanin'ny pejy.

## Fanamarihana
- Raha tianao ho azo avy ao amin'ny application tsy mila Termux: jereo `worker/README.md` (Cloudflare Workers Free).
- Cloud Functions dia mitaky Blaze (payant), ary noho izany dia tsy nampiasaina teto.
