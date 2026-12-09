# Test mise à jour (v6 -> v7) — aza esorina ny application taloha

1. Ao amin'ny v6 efa napetraka: ampio playback iray, favori, setlist, hira Baiboly/Fihirana, fond/thème, PIN, langue.
2. Alefaso: bash tools/compare_apk_signature.sh v6.apk v7.apk   (tsy maintsy OK)
3. Apetraho ny v7 ANTSIKA ny v6 (tsy mamafa). Raha misy hoe "conflit/signature" -> HAMPIHINO, aza esorina.
4. Hamarino fa mbola eo daholo: playbacks, favoris, setlists, audio Baiboly, historique, réglages audio, fond/thèmes, PIN, langue.
5. Mamarino ao amin'ny Termux (raha root/adb): filesDir/_safety/v7/ misy library.json sy jim_prefs.xml (snapshot).
