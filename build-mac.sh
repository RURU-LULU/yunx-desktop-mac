#!/bin/bash
# 云析桌面版 · macOS 编译脚本
#
# 作用：下载编译工具 → 编译 → 打包成 YunX-Desktop.app → 放进「用户/应用程序」并启动。
# 所有工具和缓存都放在本文件夹的 .mac-build 里，不改系统设置、不需要管理员密码；不想要了删掉整个文件夹即可。
#
# 用法：bash build-mac.sh            编译并安装
#       bash build-mac.sh --test     只跑单元测试
#       bash build-mac.sh --no-open  编译安装但不启动
set -euo pipefail
cd "$(dirname "$0")"
ROOT="$PWD"
WORK="$ROOT/.mac-build"
LOG="$ROOT/build-mac.log"
APP_NAME="YunX-Desktop.app"
DEST_DIR="$HOME/Applications"
mkdir -p "$WORK"
exec > >(tee "$LOG") 2>&1

fail() { echo; echo "【失败】$1"; echo "完整日志：$LOG"; exit 1; }
trap 'fail "第 $LINENO 行命令出错，请把日志发给 Claude。"' ERR

echo "== 1/4 检查环境 =="
[ "$(uname -s)" = "Darwin" ] || fail "这个脚本只能在 Mac 上运行。"
sw_vers; uname -m
case "$(uname -m)" in
  arm64) ARCH=aarch64 ;;
  *) # 在 Rosetta 终端里会显示 x86_64，但机器其实是 Apple 芯片
     if [ "$(sysctl -n hw.optional.arm64 2>/dev/null || echo 0)" = "1" ]; then
       echo "当前终端以 Rosetta 方式运行，切换到原生模式重新执行…"
       trap - ERR; exec arch -arm64 /bin/bash "$ROOT/build-mac.sh" "$@"
     fi
     ARCH=x64 ;;
esac
FREE_GB=$(df -g "$ROOT" | awk 'NR==2{print $4}')
[ "$FREE_GB" -ge 5 ] || fail "磁盘剩余 ${FREE_GB}GB，编译至少需要 5GB。"

echo "== 2/4 准备 JDK 17 =="
JDK_HOME="$WORK/jdk/Contents/Home"
if [ ! -x "$JDK_HOME/bin/jpackage" ]; then
  API="https://api.adoptium.net/v3/binary/latest/17/ga/mac/$ARCH/jdk/hotspot/normal/eclipse"
  URL=$(curl -fsS -o /dev/null -w '%{redirect_url}' "$API")
  case "$URL" in
    https://github.com/adoptium/temurin17-binaries/*) ;;
    *) fail "JDK 下载地址异常：$URL" ;;
  esac
  echo "下载 $URL"
  curl -fL --retry 3 -o "$WORK/jdk.tar.gz" "$URL"
  WANT=$(curl -fsSL --retry 3 "$URL.sha256.txt" | awk '{print $1}')
  GOT=$(shasum -a 256 "$WORK/jdk.tar.gz" | awk '{print $1}')
  [ -n "$WANT" ] && [ "$WANT" = "$GOT" ] || fail "JDK 校验值不一致，已停止。"
  echo "校验通过 $GOT"
  rm -rf "$WORK/jdk-unpack" "$WORK/jdk"; mkdir -p "$WORK/jdk-unpack"
  tar -xzf "$WORK/jdk.tar.gz" -C "$WORK/jdk-unpack"
  mv "$WORK/jdk-unpack"/* "$WORK/jdk"
  rm -rf "$WORK/jdk-unpack" "$WORK/jdk.tar.gz"
fi
export JAVA_HOME="$JDK_HOME"
export GRADLE_USER_HOME="$WORK/gradle"
"$JAVA_HOME/bin/java" -version

GRADLE=(/bin/sh "$ROOT/gradlew" --no-daemon --console=plain "-Porg.gradle.java.installations.paths=$JDK_HOME")
if [ "${1:-}" = "--test" ]; then
  echo "== 运行单元测试 =="
  "${GRADLE[@]}" :desktop:test
  echo; echo "【完成】单元测试通过。"; exit 0
fi

echo "== 3/4 编译打包（第一次要下载依赖，可能需要十几分钟）=="
"${GRADLE[@]}" :desktop:createDistributable
BUILT=$(find "$ROOT/desktop/build/compose/binaries" -maxdepth 4 -type d -name "$APP_NAME" | head -1)
[ -d "$BUILT" ] || fail "没有找到打包结果。"

echo "== 4/4 签名并安装 =="
# 本机临时签名（ad-hoc）：Apple 芯片要求所有程序都有签名才能运行
codesign --force --deep --sign - "$BUILT"
codesign --verify --deep "$BUILT"
mkdir -p "$DEST_DIR"
DEST="$DEST_DIR/$APP_NAME"
if [ -e "$DEST" ]; then
  if pgrep -f "$DEST/Contents/MacOS/" >/dev/null; then
    fail "云析正在运行，请先退出（菜单栏图标 → 退出）再重新执行。"
  fi
  mv "$DEST" "$HOME/.Trash/YunX-Desktop-$(date +%Y%m%d-%H%M%S).app"
  echo "旧版已移到废纸篓"
fi
ditto "$BUILT" "$DEST"
echo; echo "【完成】已安装到：$DEST"
[ "${1:-}" = "--no-open" ] || open "$DEST"
