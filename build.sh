#!/usr/bin/env bash
# Gradle-less build: aapt2 -> javac -> host self-check -> d8 -> zipalign -> apksigner.
# Usage: ./build.sh [install]
set -euo pipefail
cd "$(dirname "$0")"
SDK=${ANDROID_HOME:-$HOME/Android/Sdk}
BT=$SDK/build-tools/36.1.0
AJ=$SDK/platforms/android-36/android.jar
GM_JAR=libs/glyph-matrix-sdk-classes.jar

if [ ! -f "$GM_JAR" ] && [ -f libs/glyph-matrix-sdk-2.0.aar ]; then
  unzip -p libs/glyph-matrix-sdk-2.0.aar classes.jar > "$GM_JAR"
fi

rm -rf out && mkdir -p out/classes out/gen
"$BT/aapt2" compile --dir res -o out/res.zip
"$BT/aapt2" link -o out/base.apk --manifest AndroidManifest.xml -I "$AJ" \
  --java out/gen \
  --min-sdk-version 34 --target-sdk-version 36 --version-code 1 --version-name 1.0 out/res.zip

javac --release 17 -nowarn -Xlint:-options -cp "$AJ:$GM_JAR" -d out/classes \
  $(find out/gen src -name '*.java')

# Host JVM self-check (489-LED mask, all 12 effects, button events, cat statuses, AOD)
java -cp "out/classes:$AJ:$GM_JAR" dev.mur4ev.glyphmatrix.SelfCheck

"$BT/d8" --release --min-api 34 --lib "$AJ" --output out \
  $(find out/classes -name '*.class') "$GM_JAR"

cp out/base.apk out/unsigned.apk
python3 -I -c "import zipfile,sys; z=zipfile.ZipFile(sys.argv[1],'a',zipfile.ZIP_DEFLATED); z.write(sys.argv[2],'classes.dex'); z.close()" out/unsigned.apk out/classes.dex
"$BT/zipalign" -f 4 out/unsigned.apk out/aligned.apk
"$BT/apksigner" sign --ks ~/.android/debug.keystore --ks-pass pass:android --key-pass pass:android --out glyphmatrix.apk out/aligned.apk 2>/dev/null
echo "built glyphmatrix.apk"

if [ "${1:-}" = install ]; then
  adb install --no-incremental -r -g glyphmatrix.apk
  adb shell am start -n dev.mur4ev.glyphmatrix/.MainActivity
fi
