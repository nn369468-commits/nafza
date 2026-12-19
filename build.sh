#!/usr/bin/env bash
# Builds the «نافذة» APK. Needs an Android SDK (build-tools + platform) and a Java compiler.
# Override the defaults by exporting BT, PL and JDK before running, or by editing ~/sdk/env.sh.
set -e
[ -f "$HOME/sdk/env.sh" ] && source "$HOME/sdk/env.sh"
ROOT="$(cd "$(dirname "$0")" && pwd)"
OUT=$ROOT/build
VERSION_CODE=${VERSION_CODE:-3}
VERSION_NAME=${VERSION_NAME:-1.0.2}
APK="nafza-$VERSION_NAME.apk"
rm -rf "$OUT"; mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"
echo "== aapt2 compile =="
"$BT/aapt2" compile --dir "$ROOT/res" -o "$OUT/res.zip"
echo "== aapt2 link =="
"$BT/aapt2" link -o "$OUT/base.apk" -I "$PL/android.jar" \
  --manifest "$ROOT/AndroidManifest.xml" "$OUT/res.zip" \
  --java "$OUT/gen" --min-sdk-version 26 --target-sdk-version 29 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" --auto-add-overlay
echo "== compile =="
JAVAC_BIN=""
if command -v javac >/dev/null 2>&1; then JAVAC_BIN="javac";
elif [ -x "${JDK:-}/bin/javac" ]; then JAVAC_BIN="$JDK/bin/javac"; fi
if [ -n "$JAVAC_BIN" ]; then
  "$JAVAC_BIN" -source 8 -target 8 -nowarn -encoding UTF-8 \
    -bootclasspath "$PL/android.jar" -classpath "$OUT/gen" -d "$OUT/classes" \
    $(find "$ROOT/src" "$OUT/gen" -name '*.java')
else
  java -jar "${ECJ:?set ECJ to an ecj jar or install a JDK}" -source 8 -target 8 -nowarn -encoding UTF-8 \
    -bootclasspath "$PL/android.jar" -classpath "$OUT/gen" -d "$OUT/classes" \
    $(find "$ROOT/src" "$OUT/gen" -name '*.java')
fi
echo "== d8 =="
"$BT/d8" --lib "$PL/android.jar" --min-api 26 --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')
echo "== package =="
cd "$OUT/dex" && zip -q -j "$OUT/base.apk" classes.dex && cd "$ROOT"
"$BT/zipalign" -f 4 "$OUT/base.apk" "$OUT/aligned.apk"
echo "== sign =="
# مفتاح التوقيع وكلمة سره مش في الريبو. حدد المفتاح بـ SIGN_KS (الافتراضي keys/nafza.jks)
# وكلمة السر بمتغير البيئة KS_PASS، ولو مش موجود هيطلبها منك. من غيرهم الـAPK هيطلع من غير توقيع.
KS=${SIGN_KS:-$ROOT/keys/nafza.jks}
ALIAS=${SIGN_ALIAS:-nafza}
if [ -f "$KS" ] && [ -z "${KS_PASS:-}" ] && [ -t 0 ]; then
  read -rsp "كلمة سر مفتاح التوقيع: " KS_PASS; echo
fi
if [ -f "$KS" ] && [ -n "${KS_PASS:-}" ]; then
  "$BT/apksigner" sign --ks "$KS" --ks-key-alias "$ALIAS" \
    --ks-pass env:KS_PASS --key-pass env:KS_PASS \
    --out "$OUT/$APK" "$OUT/aligned.apk"
  echo "== verify =="
  "$BT/apksigner" verify --print-certs "$OUT/$APK" | head -5
  "$BT/aapt2" dump badging "$OUT/$APK" | head -8
else
  cp "$OUT/aligned.apk" "$OUT/$APK"
  echo "تحذير: مفيش مفتاح توقيع أو كلمة سر (SIGN_KS / KS_PASS) — الـAPK اتبني من غير توقيع."
fi
ls -la "$OUT/$APK"
