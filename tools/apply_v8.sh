#!/data/data/com.termux/files/usr/bin/bash
# Fampiharana ny v8 (Dictaphone + esorina ny Fihirana). Alefaso ao amin'ny ~/jim (branche build-audio).
set -e
cd ~/jim
test "$(git branch --show-current)" = "build-audio" || { echo "Tsy ao amin'ny build-audio"; exit 1; }
git tag -f backup-before-v8
git rm -q --ignore-unmatch \
  app/src/main/java/com/jimpraise/instru/HymnAudio.kt \
  app/src/main/java/com/jimpraise/instru/HymnalScreen.kt \
  app/src/main/java/com/jimpraise/instru/Hymns.kt \
  app/src/main/res/drawable-nodpi/fihirana_3d.jpg
git rm -rq --ignore-unmatch app/src/main/assets/hymns
echo "Voafafa ny rakitra Fihirana. Apetraho ny patch: unzip -o <patch4-v8.zip> -d ~/jim"
