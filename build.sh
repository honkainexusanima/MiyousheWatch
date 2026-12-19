#!/bin/bash
set -e
ROOT=$(cd "$(dirname "$0")" && pwd)
SDK=${SDK:-$ROOT/../.build/sdk}
JDK=${JDK:-$ROOT/../.build/jdk-17.0.21.1+2}
BT=$SDK/build-tools/33.0.2
AJ=$SDK/platforms/android-33/android.jar
export JAVA_HOME=$JDK
export PATH=$JDK/bin:$BT:$PATH
OUT=$ROOT/build
rm -rf "$OUT"; mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"
echo "[1/6] aapt2 compile"
"$BT/aapt2" compile --dir "$ROOT/app/src/main/res" -o "$OUT/res.zip"
echo "[2/6] aapt2 link"
"$BT/aapt2" link -o "$OUT/base.apk" -I "$AJ" --manifest "$ROOT/app/src/main/AndroidManifest.xml" \
  --java "$OUT/gen" --auto-add-overlay -A "$ROOT/app/src/main/assets" "$OUT/res.zip"
echo "[3/6] javac"
if [ ! -f "$ROOT/libs/zxing-core.jar" ]; then
  mkdir -p "$ROOT/libs"
  curl -fL --retry 3 'https://repo1.maven.org/maven2/com/google/zxing/core/3.5.3/core-3.5.3.jar' \
    -o "$ROOT/libs/zxing-core.jar"
fi
find "$ROOT/app/src/main/java" -name '*.java' > "$OUT/sources.txt"
find "$OUT/gen" -name '*.java' >> "$OUT/sources.txt"
if ! javac -source 8 -target 8 -encoding UTF-8 -cp "$ROOT/libs/zxing-core.jar" -bootclasspath "$AJ:$BT/core-lambda-stubs.jar" -d "$OUT/classes" @"$OUT/sources.txt" > "$OUT/javac.log" 2>&1; then
  cat "$OUT/javac.log"; echo "COMPILE FAILED"; exit 1
fi
cat "$OUT/javac.log"
echo "[4/6] R8 shrink"
find "$OUT/classes" -name '*.class' > "$OUT/classes.txt"
# 保留应用自身代码，只裁剪 ZXing 未使用的类和调试信息，功能不变。
"$JDK/bin/java" -cp "$BT/lib/d8.jar" com.android.tools.r8.R8 \
  --release --min-api 19 --lib "$AJ" --pg-conf "$ROOT/proguard-rules.pro" \
  --output "$OUT/dex" @"$OUT/classes.txt" "$ROOT/libs/zxing-core.jar"
echo "[5/6] package"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q -j "$OUT/unsigned.apk" classes.dex)
# 整体按 deflate 9 重压缩，不加功能、纯减体积。
python3 "$ROOT/recompress.py" "$OUT/unsigned.apk" "$OUT/unsigned9.apk"
mv "$OUT/unsigned9.apk" "$OUT/unsigned.apk"
echo "[6/6] align + sign"
"$BT/zipalign" -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
KS=$ROOT/keystore.jks
if [ ! -f "$KS" ]; then
  keytool -genkeypair -keystore "$KS" -storepass miyoushewatch -keypass miyoushewatch \
    -alias myswatch -keyalg RSA -keysize 2048 -validity 36500 \
    -dname "CN=Miyoushe Watch, OU=ThirdParty, O=Unofficial, L=Baoji, ST=Shaanxi, C=CN" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:miyoushewatch --key-pass pass:miyoushewatch \
  --out "$OUT/MiyousheWatch-armv7a.apk" "$OUT/aligned.apk"
"$BT/zipalign" -c 4 "$OUT/MiyousheWatch-armv7a.apk"
echo "OK: $OUT/MiyousheWatch-armv7a.apk"
ls -lh "$OUT/MiyousheWatch-armv7a.apk"
