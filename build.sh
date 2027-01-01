#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
SDK_DIR="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/Library/Android/sdk}}"

if [ -z "${BUILD_TOOLS:-}" ]; then
  BUILD_TOOLS="$(find "$SDK_DIR/build-tools" -mindepth 1 -maxdepth 1 -type d 2>/dev/null | sort -V | tail -n 1 || true)"
fi

if [ -z "${ANDROID_JAR:-}" ]; then
  ANDROID_JAR="$(find "$SDK_DIR/platforms" -name android.jar 2>/dev/null | sort -V | tail -n 1 || true)"
fi

if [ -z "${ANDROID_JAR:-}" ] || [ ! -f "$ANDROID_JAR" ]; then
  echo "Error: android.jar not found. Set ANDROID_SDK_ROOT or ANDROID_JAR." >&2
  exit 1
fi

if [ -z "${BUILD_TOOLS:-}" ] || [ ! -x "$BUILD_TOOLS/aapt2" ]; then
  echo "Error: Android build-tools (aapt2/d8/zipalign/apksigner) not found. Set BUILD_TOOLS or ANDROID_SDK_ROOT." >&2
  exit 1
fi

AAPT2="$BUILD_TOOLS/aapt2"
D8="$BUILD_TOOLS/d8"
ZIPALIGN="$BUILD_TOOLS/zipalign"
APKSIGNER="$BUILD_TOOLS/apksigner"

OUT_DIR="$PROJECT_DIR/build"
GEN_DIR="$OUT_DIR/gen"
OBJ_DIR="$OUT_DIR/obj"
DEX_DIR="$OUT_DIR/dex"
RES_ZIP="$OUT_DIR/resources.zip"
UNSIGNED_APK="$OUT_DIR/unsigned.apk"
ALIGNED_APK="$OUT_DIR/aligned.apk"
FINAL_APK="$OUT_DIR/ai-voice-switcher-release.apk"
KEYSTORE="${KEYSTORE_PATH:-$OUT_DIR/debug.keystore}"
KS_PASS="${KEYSTORE_PASS:-android}"
KEY_ALIAS="${KEY_ALIAS:-androiddebugkey}"

rm -rf "$GEN_DIR" "$OBJ_DIR" "$DEX_DIR" "$RES_ZIP" "$UNSIGNED_APK" "$ALIGNED_APK" "$FINAL_APK"
mkdir -p "$GEN_DIR" "$OBJ_DIR" "$DEX_DIR"

echo "[1/5] Compiling resources with aapt2..."
"$AAPT2" compile --dir "$PROJECT_DIR/app/src/main/res" -o "$RES_ZIP"

"$AAPT2" link \
  -I "$ANDROID_JAR" \
  --manifest "$PROJECT_DIR/app/src/main/AndroidManifest.xml" \
  --java "$GEN_DIR" \
  -o "$UNSIGNED_APK" \
  "$RES_ZIP"

echo "[2/5] Compiling Java sources..."
JAVA_FILES=()
while IFS= read -r f; do
  JAVA_FILES+=("$f")
done < <(find "$PROJECT_DIR/app/src/main/java" "$GEN_DIR" -name "*.java")

javac --release 17 \
  -encoding UTF-8 \
  -classpath "$ANDROID_JAR" \
  -d "$OBJ_DIR" \
  "${JAVA_FILES[@]}"

echo "[3/5] Converting bytecode to DEX with d8..."
CLASS_FILES=()
while IFS= read -r c; do
  CLASS_FILES+=("$c")
done < <(find "$OBJ_DIR" -name "*.class")

"$D8" --min-api 29 --lib "$ANDROID_JAR" --output "$DEX_DIR" "${CLASS_FILES[@]}"

(cd "$DEX_DIR" && zip -q "$UNSIGNED_APK" classes*.dex)

echo "[4/5] Aligning APK with zipalign..."
"$ZIPALIGN" -f -p 4 "$UNSIGNED_APK" "$ALIGNED_APK"

echo "[5/5] Signing APK with apksigner..."
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair \
    -keystore "$KEYSTORE" \
    -storepass "$KS_PASS" \
    -keypass "$KS_PASS" \
    -alias "$KEY_ALIAS" \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -dname "CN=VoiceAssistantSwitcher,O=OpenSource,C=US" >/dev/null 2>&1
fi

"$APKSIGNER" sign \
  --ks "$KEYSTORE" \
  --ks-pass "pass:$KS_PASS" \
  --key-pass "pass:$KS_PASS" \
  --ks-key-alias "$KEY_ALIAS" \
  --out "$FINAL_APK" \
  "$ALIGNED_APK"

"$APKSIGNER" verify --verbose "$FINAL_APK" | head -n 5
ls -lh "$FINAL_APK"
