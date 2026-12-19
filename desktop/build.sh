#!/usr/bin/env bash
# 桌面版构建：需要 JDK 17+（javac / jar / jpackage / jlink）。
set -e
cd "$(dirname "$0")"
JDK="${JDK:-java}"
JAVAC="${JAVAC:-javac}"
JAR="${JAR:-jar}"
JPACKAGE="${JPACKAGE:-jpackage}"
rm -rf out dist && mkdir -p out dist
$JAVAC -encoding UTF-8 -cp libs/json.jar -d out src/com/miyoushe/desktop/*.java
cp -r out/* dist/ && (cd dist && $JAR xf ../libs/json.jar)
mkdir -p build && $JAR --create --file build/app.jar --main-class com.miyoushe.desktop.Main -C dist .
echo "OK: $(pwd)/build/app.jar"
# 需要完整运行时时可再执行：
#   $JPACKAGE --type app-image --name miyoushe-watch --input pkginput --main-jar miyoushe-watch.jar \
#     --main-class com.miyoushe.desktop.Main --runtime-image jre-min --dest build/appimage
