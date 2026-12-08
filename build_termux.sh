#!/data/data/com.termux/files/usr/bin/bash
# Build Jim Praise Instru ao amin'ny Termux (APK + AAB). Alefaso ao amin'ny lahatahiry misy ity rakitra ity:
#   bash build_termux.sh
set -e
pkg update -y
pkg install -y openjdk-21 gradle wget unzip aapt2 git
export JAVA_HOME=$PREFIX/lib/jvm/java-21-openjdk
SDK=$HOME/android-sdk
if [ ! -d "$SDK/platforms/android-34" ]; then
  mkdir -p "$SDK/cmdline-tools" && cd "$SDK/cmdline-tools"
  wget -q https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip -O t.zip
  unzip -q t.zip && mv cmdline-tools latest && rm t.zip
  yes | "$SDK/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK" "platforms;android-34" "build-tools;34.0.0" || true
  cd - >/dev/null
fi
cd "$(dirname "$0")"
echo "sdk.dir=$SDK" > local.properties
# aapt2 natif Termux (ny an'ny Maven dia tsy mandeha amin'ny ARM Termux)
grep -q aapt2FromMavenOverride gradle.properties || echo "android.aapt2FromMavenOverride=$PREFIX/bin/aapt2" >> gradle.properties
gradle --no-daemon assembleDebug bundleDebug
mkdir -p ~/storage/downloads 2>/dev/null || true
cp app/build/outputs/apk/debug/app-debug.apk ~/JimPraise-debug.apk
cp app/build/outputs/bundle/debug/app-debug.aab ~/JimPraise-debug.aab
echo "Vita: ~/JimPraise-debug.apk  ~/JimPraise-debug.aab"
