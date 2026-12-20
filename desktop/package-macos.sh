#!/usr/bin/env bash
# 生成 macOS 双架构 .app（Intel x64 / Apple 芯片 arm64），内置精简 JRE
# 用法：VER=2.1.97 CODE=120 ./package-macos.sh
set -e
cd "$(dirname "$0")"
VER="${VER:?需要 VER}"
CODE="${CODE:?需要 CODE}"
OUT="build"
APPNAME="MiyousheWatch"
JRE_DIR="${JRE_DIR:-$(pwd)/.macjre}"
mkdir -p "$JRE_DIR"
base="https://github.com/adoptium/temurin17-binaries/releases/download/jdk-17.0.21.1%2B2"
for a in x64 aarch64; do
  f="$JRE_DIR/jre-$a.tar.gz"
  if [ ! -s "$f" ]; then
    echo "下载 macOS $a 运行时"
    curl -fL --retry 3 -o "$f" "$base/OpenJDK17U-jre_${a}_mac_hotspot_17.0.21.1_2.tar.gz"
  fi
done
TARBALLS=(x64:$JRE_DIR/jre-x64.tar.gz:macos-x64 arm64:$JRE_DIR/jre-aarch64.tar.gz:macos-arm64)

mktplist() { # $1=version $2=code
cat <<EOF
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
    <key>CFBundleName</key><string>$APPNAME</string>
    <key>CFBundleDisplayName</key><string>米游社</string>
    <key>CFBundleIdentifier</key><string>com.miyoushe.desktop</string>
    <key>CFBundleExecutable</key><string>$APPNAME</string>
    <key>CFBundleIconFile</key><string>appicon</string>
    <key>CFBundlePackageType</key><string>APPL</string>
    <key>CFBundleShortVersionString</key><string>$1</string>
    <key>CFBundleVersion</key><string>$2</string>
    <key>CFBundleInfoDictionaryVersion</key><string>6.0</string>
    <key>LSMinimumSystemVersion</key><string>11.0</string>
    <key>NSHighResolutionCapable</key><true/>
    <key>NSPrincipalClass</key><string>NSApplication</string>
    <key>LSApplicationCategoryType</key><string>public.app-category.social-networking</string>
</dict>
</plist>
EOF
}

icon() { # 由 256x256 png 生成 icns（ic08=256, ic09=512 同图）
python3 - "$1" "$2" <<'PY'
import struct,sys
png=open(sys.argv[1],'rb').read()
def ent(t,d): return t.encode()+struct.pack('>I',len(d)+8)+d
body=ent('ic08',png)+ent('ic09',png)
open(sys.argv[2],'wb').write(b'icns'+struct.pack('>I',len(body)+8)+body)
PY
}

for row in "${TARBALLS[@]}"; do
  arch="${row%%:*}"; rest="${row#*:}"; tgz="${rest%%:*}"; tag="${rest##*:}"
  echo "[$arch] 组装 .app"
  rm -rf "$OUT/$tag" && mkdir -p "$OUT/$tag"
  app="$OUT/$tag/$APPNAME.app"
  mkdir -p "$app/Contents/MacOS" "$app/Contents/Resources/app" "$app/Contents/Resources/jre"
  mktplist "$VER" "$CODE" > "$app/Contents/Info.plist"
  cp "$OUT/app.jar" "$app/Contents/Resources/app/MiyousheWatch.jar"
  icon "$OUT/appimage/miyoushe-watch/lib/miyoushe-watch.png" "$app/Contents/Resources/appicon.icns"
  tmp=$(mktemp -d); tar -C "$tmp" -xzf "$tgz"
  cp -R "$tmp"/*jre*/Contents/Home/* "$app/Contents/Resources/jre/"
  rm -rf "$tmp"
  chmod +x "$app/Contents/Resources/jre/bin/java"
  cat > "$app/Contents/MacOS/$APPNAME" <<'EOF'
#!/bin/sh
DIR=$(cd "$(dirname "$0")/.." && pwd)
exec "$DIR/Resources/jre/bin/java" -Xmx768m -Dapple.awt.application.name=米游社 \
  -jar "$DIR/Resources/app/MiyousheWatch.jar" "$@"
EOF
  chmod +x "$app/Contents/MacOS/$APPNAME"
  cat > "$OUT/$tag/首次打开.txt" <<'EOF'
本程序未做 Apple 公证。首次打开请右键点 MiyousheWatch.app → 打开 → 再点「打开」；
若提示已损坏，终端执行：xattr -dr com.apple.quarantine MiyousheWatch.app
EOF
  name="MiyousheWatch-$VER-$tag.zip"
  rm -f "$OUT/$name"
  (cd "$OUT/$tag" && zip -qry "../$name" .)
  echo "    $name $(stat -c%s "$OUT/$name")"
done
