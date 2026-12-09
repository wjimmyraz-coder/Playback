#!/usr/bin/env bash
# Manao APK Release + AAB signé amin'ny keystore app/jim.keystore (applicationId com.jimpraise.instru).
set -e
[ -f app/jim.keystore ] || { echo "ERREUR: app/jim.keystore tsy hita. Apetraho ny keystore ORIGINAL (signature tokony hitovy)."; exit 2; }
command -v gradle >/dev/null || { echo "ERREUR: gradle 8.10.x + Android SDK (compileSdk 34) ilaina."; exit 2; }
gradle --no-daemon clean assembleRelease bundleRelease
ls -la app/build/outputs/apk/release/*.apk app/build/outputs/bundle/release/*.aab
