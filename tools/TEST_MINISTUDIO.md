# Mini Studio — étape 1 : tests à faire sur téléphone

Portée de l'étape 1 : projets, import MP3/WAV, multipiste, waveform, volume/pan/mute/solo,
couper/dupliquer/supprimer/déplacer, Undo/Redo, sauvegarde auto, détection tonalité/BPM de l'instrumental.
NON inclus encore : enregistrement vocal, métronome, effets, Auto-Tune, export (étapes 2 à 5).

1. Accueil -> tuile « Mini Studio » (ou menu latéral). REC / Dictaphone / lecteur : inchangés.
2. « Nouveau projet » -> ouvre l'éditeur. « Importer instrumental » -> choisir un MP3 puis un WAV (44.1k et 48k).
   Vérifier : barre de progression, waveform visible, tonalité + BPM affichés en haut.
3. Lecture / Pause / Stop, toucher la règle ou une zone vide pour déplacer le curseur, zoom +/-.
4. Volume, Pan (toucher près du centre = 0), M (mute), S (solo) : doivent s'entendre en direct pendant la lecture.
5. Toucher un clip (cadre blanc) -> Couper au curseur, Dupliquer, Supprimer ; glisser un clip pour le déplacer.
6. Undo / Redo après chacune de ces actions.
7. Quitter puis rouvrir le projet : tout doit être restauré (pistes, réglages, clips).
8. Tester un instrumental long (> 5 min) : pas de saccade, mémoire stable.
9. Vérifier que REC, Dictaphone, lecteur audio, Firebase/Notifications/Admin n'ont pas changé.

## Étape 1b — « Envoyer vers Mini Studio » (versionCode 20)

1. Bibliothèque -> Playbacks complets (ou Concert) -> menu ⋮ d'un playback -> « Envoyer vers Mini Studio ».
   Choisir « Nouveau projet » ou ajouter à un projet existant. Le Mini Studio s'ouvre à la fin avec le playback en piste instrumentale.
2. Dans le lecteur, régler vitesse (ex. 0,85×) et transposition (ex. +2), puis renvoyer : la tonalité et le BPM affichés dans le clip
   doivent suivre (tonalité décalée, BPM × vitesse) et l'audio doit être à la bonne hauteur / bon tempo.
3. Concert -> bouton « Envoyer le Concert vers Mini Studio » : un seul piste « Concert », un clip par playback, dans l'ordre de la liste, 1,5 s d'écart.
4. Renvoyer le même playback avec les mêmes réglages : doit être instantané (cache partagé), aucun nouveau gros fichier.
5. Supprimer le projet Mini Studio : le cache inutilisé est nettoyé. Les fichiers de la Bibliothèque restent intacts.
6. Pendant l'envoi : l'interface et le lecteur restent fluides ; « En arrière-plan » et « Annuler » fonctionnent.
