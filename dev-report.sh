#!/usr/bin/env bash
# 报表服务开发联调启动脚本
#
# 用法：在 weixuan-report 项目根目录执行 ./dev-report.sh
#   - 后端：http://127.0.0.1:18080（不要用 8080，已被 archives-server 占用）
#   - 前端：http://127.0.0.1:5173（Vite，base=/weixuan-report/，与交付版静态资源路径一致）
# 停止：Ctrl+C 会同时停掉前后端
#
# 配合档案前端联调：在 sm-archives/archives-ui 下用 npm run dev:report 启动，
# 报表菜单 iframe 会自动指向这里的 5173/18080；交付时改回 npm run dev 即可。

set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
WEB_DIR="$ROOT/weixuan-report-web"
# 版本在 pom 里是 1.0.0-SNAPSHOT，产物名会带版本号，不要写死 1.0.0。
BOOT_JAR=""
for candidate in "$ROOT"/weixuan-report-boot/target/weixuan-report-boot-*-exec.jar; do
  if [ -f "$candidate" ]; then
    BOOT_JAR="$candidate"
  fi
done

if [ -z "$BOOT_JAR" ]; then
  echo "未找到 weixuan-report-boot/target/weixuan-report-boot-*-exec.jar，请先在项目根目录执行：mvn -DskipTests package"
  exit 1
fi

# 工程按 JDK 1.8 编译。本机默认 java 往往是 21，Spring Boot 2.7 在 21 上会启动失败。
if /usr/libexec/java_home -v 1.8 >/dev/null 2>&1; then
  export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)"
  export PATH="$JAVA_HOME/bin:$PATH"
fi

# H2 文件库路径相对于工作目录（$ROOT/data），必须在该目录下启动。
cd "$ROOT"
echo "[1/2] 启动报表后端 :18080 （Java：${JAVA_HOME:-$(command -v java)}）..."
# 如需与档案库共用同一数据库，可追加命令行参数覆盖 standalone 配置，例如：
#   --spring.datasource.url=jdbc:highgo://127.0.0.1:5866/archives \
#   --spring.datasource.driver-class-name=com.highgo.jdbc.Driver \
#   --spring.datasource.username=xxx --spring.datasource.password=xxx
java -jar "$BOOT_JAR" \
  --server.port=18080 \
  --weixuan.schema.auto-create=true &
BACKEND_PID=$!

# Vite 5 需要 Node 18+。非交互 shell 不会加载 nvm，PATH 里可能仍是 Node 14。
if ! node -e 'process.exit(Number(process.versions.node.split(".")[0]) >= 18 ? 0 : 1)' >/dev/null 2>&1; then
  NODE_BIN=""
  for candidate in "$HOME"/.nvm/versions/node/v*/bin/node; do
    if [ -x "$candidate" ]; then
      ver_dir="$(dirname "$(dirname "$candidate")")"
      major="$(basename "$ver_dir" | sed 's/^v//' | cut -d. -f1)"
      if [ "$major" -ge 18 ]; then
        NODE_BIN="$(dirname "$candidate")"
      fi
    fi
  done
  if [ -z "$NODE_BIN" ]; then
    echo "Vite 5 需要 Node 18 及以上，当前是 $(node -v 2>/dev/null || echo unknown)"
    exit 1
  fi
  export PATH="${NODE_BIN}:$PATH"
fi

echo "[2/2] 启动报表前端 :5173 （Node：$(node -v)）..."
cd "$WEB_DIR"
VITE_WEIXUAN_BASE=/weixuan-report/ npm run dev &
FRONTEND_PID=$!

trap 'kill "$BACKEND_PID" "$FRONTEND_PID" 2>/dev/null || true' EXIT INT TERM
wait
