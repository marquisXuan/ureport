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
BOOT_JAR="$ROOT/weixuan-report-boot/target/weixuan-report-boot-1.0.0-exec.jar"
WEB_DIR="$ROOT/weixuan-report-web"

if [ ! -f "$BOOT_JAR" ]; then
  echo "未找到 $BOOT_JAR，请先在项目根目录执行：mvn -DskipTests package"
  exit 1
fi

# H2 文件库路径相对于工作目录（$ROOT/data），必须在该目录下启动。
cd "$ROOT"
echo "[1/2] 启动报表后端 :18080 ..."
# 如需与档案库共用同一数据库，可追加命令行参数覆盖 standalone 配置，例如：
#   --spring.datasource.url=jdbc:highgo://127.0.0.1:5866/archives \
#   --spring.datasource.driver-class-name=com.highgo.jdbc.Driver \
#   --spring.datasource.username=xxx --spring.datasource.password=xxx
java -jar "$BOOT_JAR" \
  --server.port=18080 \
  --weixuan.schema.auto-create=true &
BACKEND_PID=$!

echo "[2/2] 启动报表前端 :5173 ..."
cd "$WEB_DIR"
VITE_WEIXUAN_BASE=/weixuan-report/ npm run dev &
FRONTEND_PID=$!

trap 'kill "$BACKEND_PID" "$FRONTEND_PID" 2>/dev/null || true' EXIT INT TERM
wait
