#!/data/data/com.termux/files/usr/bin/bash
# Fampiasana: bash tools/compare_apk_signature.sh ancien.apk nouveau.apk
# Mamarino fa mitovy ny signature (SHA-256) an'ny APK roa. Raha tsy mitovy, TSY ho tafapetraka ho "mise à jour"
# ny vaovao (ho voatery hesorina ny taloha = very ny données). Aza mampiakatra raha tsy mitovy.
set -e
command -v apksigner >/dev/null || { echo "pkg install apksigner"; exit 2; }
fp() { apksigner verify --print-certs "$1" | grep -i "certificate SHA-256" | head -1 | awk '{print $NF}'; }
A=$(fp "$1"); B=$(fp "$2")
echo "ancien : $A"
echo "nouveau: $B"
if [ -n "$A" ] && [ "$A" = "$B" ]; then echo "OK: signature mitovy"; else echo "ERREUR: signature tsy mitovy -> aza ampiasaina"; exit 1; fi
