#!/bin/sh
# 米多：一键编译并取出可安装的 debug APK
# 用法（AndroidIDE 终端，先 cd 到工程根目录）：
#   sh build-apk.sh
# 产物会额外复制到 /sdcard/Download/Miduo-debug.apk，方便直接点击安装。
set -e

cd "$(dirname "$0")" || exit 1
echo "工程目录: $(pwd)"

# AndroidIDE 自带 Gradle；若用标准 Android Studio 且 wrapper 完整，则退回 gradlew
if command -v gradle >/dev/null 2>&1; then
    GRADLE="gradle"
elif [ -f gradle/wrapper/gradle-wrapper.jar ] && [ -f gradlew ]; then
    GRADLE="sh ./gradlew"
else
    echo "没找到可用的 Gradle。"
    echo "AndroidIDE 请用右上角 Run tasks 执行 :app:assembleDebug，"
    echo "或补齐 gradle/wrapper/gradle-wrapper.jar 后重试本脚本。"
    exit 1
fi

echo "使用: $GRADLE :app:assembleDebug"
$GRADLE :app:assembleDebug --no-daemon

APK="app/build/outputs/apk/debug/app-debug.apk"
if [ ! -f "$APK" ]; then
    echo "构建结束，但没找到 $APK"
    echo "请把编译报错贴出来。"
    exit 1
fi

DEST_DIR="${EXTERNAL_STORAGE:-/sdcard}/Download"
mkdir -p "$DEST_DIR" 2>/dev/null || DEST_DIR="."
DEST="$DEST_DIR/Miduo-debug.apk"
cp "$APK" "$DEST"

echo ""
echo "========== 完成 =========="
echo "工程内: $(pwd)/$APK"
echo "易取用: $DEST"
echo "大小:   $(wc -c < "$APK") 字节"
echo "包名:   com.miduo.accountmanager.debug（debug 签名，可直接安装）"
echo "=========================="
