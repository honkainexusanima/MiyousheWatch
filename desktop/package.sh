#!/usr/bin/env bash
# 桌面版全平台打包：Linux app-image / deb / Linux 便携 tar / Windows zip / jar
# 用法：VER=2.1.97 CODE=120 ./package.sh
set -e
cd "$(dirname "$0")"
JDK="${JDK:-/home/user/Doubao/chats/38455948808671234/.build/jdk-17.0.21.1+2}"
export PATH="$JDK/bin:$PATH"
VER="${VER:?需要 VER，例如 2.1.97}"
OUT="build"

echo "[1/6] 编译 jar"
rm -rf out dist "$OUT/app.jar" "$OUT/appimage"
mkdir -p out dist "$OUT"
javac -encoding UTF-8 -cp libs/json.jar -d out src/com/miyoushe/desktop/*.java
cp -r out/* dist/
(cd dist && jar xf ../libs/json.jar)
jar --create --file "$OUT/app.jar" --main-class com.miyoushe.desktop.Main -C dist .
echo "    app.jar $(stat -c%s "$OUT/app.jar")"

echo "[2/6] Linux app-image"
cp "$OUT/app.jar" pkginput/miyoushe-watch.jar
jpackage --type app-image --name miyoushe-watch --input pkginput \
  --main-jar miyoushe-watch.jar --main-class com.miyoushe.desktop.Main \
  --runtime-image jre-min --app-version "$VER" --dest "$OUT/appimage" >/dev/null
cp build/appimage/miyoushe-watch/lib/miyoushe-watch.png "$OUT/appimage/miyoushe-watch/lib/" 2>/dev/null || true

echo "[3/6] Linux 便携 tar.gz"
rm -f "$OUT/MiyousheWatch-$VER-linux-x64.tar.gz"
tar -C "$OUT/appimage" -czf "$OUT/MiyousheWatch-$VER-linux-x64.tar.gz" miyoushe-watch

echo "[4/6] deb"
rm -rf debroot/opt/miyoushe-watch
cp -r "$OUT/appimage/miyoushe-watch" debroot/opt/miyoushe-watch
sed -i "s/^Version: .*/Version: $VER/" debroot/DEBIAN/control
rm -f "$OUT/MiyousheWatch-desktop-$VER-amd64.deb"
dpkg-deb --build --root-owner-group debroot "$OUT/MiyousheWatch-desktop-$VER-amd64.deb" >/dev/null

echo "[5/6] Windows zip"
cp "$OUT/app.jar" winpkg/MiyousheWatch.jar
rm -f "$OUT/MiyousheWatch-$VER-windows-x64.zip"
(cd winpkg && zip -qr "../$OUT/MiyousheWatch-$VER-windows-x64.zip" .)

echo "[6/6] 通用 jar"
cp "$OUT/app.jar" "$OUT/MiyousheWatch-$VER.jar"

echo "完成："
ls -l "$OUT"/*"$VER"* "$OUT/app.jar"
