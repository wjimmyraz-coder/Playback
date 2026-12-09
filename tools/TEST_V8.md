# Test v8 (versionCode 8, 1.3.0) — tsy mbola voatest amin'ny appareil tena izy

## A. Mise à jour sy angona (PRIORITÉ ABSOLUE)
1. bash tools/compare_apk_signature.sh v7.apk v8.apk  -> tsy maintsy OK (signature mitovy).
2. Apetraho ny v8 ANTSIKA ny v7 (tsy mamafa). Hamarino fa mbola eo: playbacks, favoris, setlists, audio Baiboly téléchargé,
   historique/favoris Baiboly, réglages audio, thèmes/fond, PIN, langue, ary ny enregistrements Dictaphone (rehefa misy).
3. Ny Fihirana ihany no tokony ho lasa (hymns.db, files/hymn_audio, réglages hymn_*). Snapshot: files/_safety/v8/.

## B. Dictaphone
- Accueil > tuile Dictaphone, ary ny barre ambany sy ny menu.
- Enregistrer -> alalana microphone (voalohany ihany) -> timer + waveform mihetsika.
- Pause / Reprendre / Stop. Stop -> miseho ao amin'ny lisitra (daty, faharetana, habe).
- Maty ny écran mandritra ny 2-3 min: mitohy ny fandraisana (notification misy Pause/Stop).
- Notification: Pause, Reprendre, Stop mandeha.
- M4A sy WAV, kalitao 3 (soloina alohan'ny fandraisana).
- Mihaino, seek, renommer, rechercher, partager, exporter, supprimer (misy confirmation).
- Sauvegarde zip -> fafao ny iray -> Restaurer: miverina ny very, tsy misy lasa solo.
- Mandeha offline (mode avion).
- Tsy misy fandefasana na inona na inona mankany amin'ny serveur.

## C. Audio Baiboly en arrière-plan
- Alefaso ny audio, maty ny écran: mitohy. Mivoaka any amin'ny Accueil: mitohy. Notification/écran verrouillé: play/pause/stop.
- Akatony ny app (recents) raha mihaino: mitohy; rehefa ajanona, voatahiry ny position farany.
- Mihaino Baiboly, avy eo alefa ny playback na ny fihainoana fandraisana: mijanona ny teo aloha (audio focus), tsy misy fifandonana.
- Audio Baiboly téléchargé: mbola eo.
