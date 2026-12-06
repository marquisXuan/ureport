#!/usr/bin/env bash
# 薇轩报表打包脚本（命令行 convenience；用 IDEA 的话直接在 Maven 面板勾选 public / lan profile 即可）
#
# 用法：
#   ./package.sh                       交互选择 公网 / 局域网
#   ./package.sh public                公网（182.92.157.104），在外面用
#   ./package.sh lan                   局域网（192.168.231.34），在家用
#   ./package.sh lan install -DskipTests    profile 之后的参数原样传给 mvn
#
# 说明：
#   - -P public / -P lan 决定 pom 里仓库地址与仓库 id；
#   - ~/.m2/settings.xml 已把 nexus-public / nexus-lan 排除在 mirror 之外，
#     并配了对应凭据，所以不需要临时 settings，IDEA 与命令行行为一致；
#   - 默认执行 clean package -DskipTests。

set -Eeuo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
PUBLIC_HOST="182.92.157.104"
LAN_HOST="192.168.231.34"

PROFILE="${1:-}"
if [[ -n "$PROFILE" ]]; then
  shift
fi

if [[ -z "$PROFILE" ]]; then
  printf '\n========== 薇轩报表打包 ==========\n'
  printf '请选择网络（Nexus 仓库地址）：\n'
  printf '  1. public  公网 %s（在外面用，默认）\n' "$PUBLIC_HOST"
  printf '  2. lan     局域网 %s（在家用）\n' "$LAN_HOST"
  while true; do
    read -r -p '请输入序号 [1-2，默认 1]：' CHOICE
    case "${CHOICE:-1}" in
      1|public) PROFILE=public; break ;;
      2|lan) PROFILE=lan; break ;;
      *) printf '输入无效，请重新选择。\n' ;;
    esac
  done
fi

case "$PROFILE" in
  public) HOST="$PUBLIC_HOST" ;;
  lan) HOST="$LAN_HOST" ;;
  *) printf '不支持的网络：%s（仅支持 public 或 lan）\n' "$PROFILE" >&2; exit 1 ;;
esac

MVN_ARGS=("$@")
if (( ${#MVN_ARGS[@]} == 0 )); then
  MVN_ARGS=(clean package -DskipTests)
fi

printf '\n[信息] 网络：%s（Nexus %s:8081）\n' "$PROFILE" "$HOST"
printf '[信息] Maven 参数：%s\n' "${MVN_ARGS[*]}"
cd "$ROOT"
mvn -P"$PROFILE" "${MVN_ARGS[@]}"
