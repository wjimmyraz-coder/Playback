# Fihirana FFPM (v11 / 1.4.0) — fanaraha-maso alohan'ny fampiakarana

Angona: `app/src/main/assets/hymns/{ffpm,fanampiny,antema}.json` = fichier vaovao tsy novana (cmp mitovy tanteraka).
FFPM 814 · Fanampiny 54 · Antema 24 = 892 hira (tsy misy doublon). FF 17 "Ho avy ny maraina" nampiana (andininy 2 + fiverenany) avy amin'ny fihirana.org, ary nosoloina ny diso soratra telo (O, Nefa, tsara).
Ny lohateny foana ao amin'ny FFPM dia tazonina foana; "Hira N" no soratra fampisehoana fotsiny.

## Fanamarinana
1. Fandraisana: tuile « Fihirana FFPM » + onglet « FFPM » ao amin'ny barre ambany + drawer.
2. Recherche: "12" (laharana), "Andriananahary" (tononkira/lohateny), "masina indrindra".
3. Favoris: kintana ao amin'ny lisitra sy ao amin'ny famakiana; "Hira tiana" mijanona rehefa mikatona ny app.
4. A/A: Tune = thème/loko soratra/loko fond/haben'ny soratra/hafainganana.
5. Plein écran (icône Fullscreen) sy Projection (icône Slideshow, ampahany isaky ny pejy).
6. Auto: bokotra Auto → défilement; slider hafainganana; mijanona any amin'ny farany.
7. Mode avion: mbola mandeha daholo (assets ao anaty APK).
8. Fiteny: MG/FR/EN ao amin'ny Réglages → miova avy hatrany ny interface.
9. Baiboly, Dictaphone, lecteur audio, À propos: tsy novana. Donnée efa misy (library, setlists, prefs): tsy novana (fanalahidy `ffpm_*` vaovao; `SafeFile` tsy novana, CURRENT_DATA_VERSION=2).

## Build signé (ao amin'ny milina misy Android SDK + keystore)
    export JIM_KEYSTORE_PASSWORD=... JIM_KEY_ALIAS=... JIM_KEY_PASSWORD=...
    # apetraho ny keystore ORIGINAL amin'ny app/jim.keystore (mitovy amin'ilay nanao ny APK taloha)
    bash tools/build_release.sh
    bash tools/compare_apk_signature.sh ancien.apk app/build/outputs/apk/release/app-release.apk
