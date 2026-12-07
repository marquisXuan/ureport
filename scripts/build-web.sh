#!/usr/bin/env bash
# 构建报表前端，并把 dist 同步到 starter 的静态资源目录。
#
# 由 weixuan-report-starter 的 maven package 生命周期自动调用；
# 也可以手动执行：./scripts/build-web.sh
#
# 同步目标有两处：
#   1. src/main/resources/META-INF/resources/weixuan-report/（源码目录，IDEA 直接运行时也用得到）
#   2. target/classes/META-INF/resources/weixuan-report/（Maven 打包真正进 jar 的目录）
#
# 可用 -Dweb.build.skip=true 跳过自动构建。

set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
WEB_DIR="$ROOT/weixuan-report-web"
STARTER_DIR="$ROOT/weixuan-report-starter"
DIST_DIR="$WEB_DIR/dist"
STATIC_REL="META-INF/resources/weixuan-report"
SRC_STATIC_DIR="$STARTER_DIR/src/main/resources/$STATIC_REL"
CLASS_STATIC_DIR="$STARTER_DIR/target/classes/$STATIC_REL"

info() { printf '\n[前端构建] %s\n' "$*"; }
die() { printf '\n[前端构建失败] %s\n' "$*" >&2; exit 1; }

if [[ ! -d "$WEB_DIR" ]]; then
  die "前端目录不存在：$WEB_DIR"
fi

# Vite 5 需要 Node 18+。非交互 shell 的 PATH 可能是老版本，优先用 nvm 下的高版本。
node_major() {
  node -e 'process.stdout.write(String(Number(process.versions.node.split(".")[0])))' 2>/dev/null || echo 0
}

CURRENT_MAJOR=$(node_major)
if (( CURRENT_MAJOR < 18 )); then
  CANDIDATE=""
  for bin in "$HOME"/.nvm/versions/node/v*/bin/node; do
    [[ -x "$bin" ]] || continue
    major=$("$bin" -e 'process.stdout.write(String(Number(process.versions.node.split(".")[0])))' 2>/dev/null || echo 0)
    if (( major >= 18 )); then
      CANDIDATE="$(dirname "$bin")"
    fi
  done
  [[ -n "$CANDIDATE" ]] || die "Vite 5 需要 Node 18+，当前是 $(node -v 2>/dev/null || echo unknown)，且没找到 nvm 的高版本。"
  export PATH="$CANDIDATE:$PATH"
fi

command -v npm >/dev/null 2>&1 || die "未找到 npm。"
info "Node $(node -v)，npm $(npm -v)"

cd "$WEB_DIR"
VITE_WEIXUAN_BASE=/weixuan-report/ npm run build

[[ -f "$DIST_DIR/index.html" ]] || die "前端构建完成但没找到 $DIST_DIR/index.html"

mkdir -p "$SRC_STATIC_DIR" "$CLASS_STATIC_DIR"
rsync -a --delete "$DIST_DIR/" "$SRC_STATIC_DIR/"
rsync -a --delete "$DIST_DIR/" "$CLASS_STATIC_DIR/"

info "前端资源已同步："
printf '  %s\n' "$SRC_STATIC_DIR"
printf '  %s\n' "$CLASS_STATIC_DIR"
