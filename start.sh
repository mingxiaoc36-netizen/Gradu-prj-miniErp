#!/usr/bin/env bash
# 仓库进销存系统 - Git Bash / Linux / macOS 一键启动
# 用法：在本文件所在目录执行  bash start.sh
# 按 Ctrl+C 会同时停止前后端
set -e
cd "$(dirname "$0")"

# --- 1. 环境路径：本机 JDK / Maven 换位置时，只改这两行 ---
export JAVA_HOME="${WAREHOUSE_JAVA_HOME:-D:/HMCL-3.5.7/jdk-17.0.11.9-hotspot}"
MVN="${WAREHOUSE_MAVEN_HOME:-D:/tools/apache-maven-3.9.9}/bin/mvn"
export PATH="$JAVA_HOME/bin:$PATH"

# --- 2. 启动前检查 ---
if [ ! -f "$JAVA_HOME/bin/java" ] && [ ! -f "$JAVA_HOME/bin/java.exe" ]; then
  echo "[错误] 找不到 JDK 17：$JAVA_HOME（可设 WAREHOUSE_JAVA_HOME 覆盖）"; exit 1
fi
if [ ! -f "$MVN" ] && [ ! -f "$MVN.cmd" ]; then
  echo "[错误] 找不到 Maven：$MVN（可设 WAREHOUSE_MAVEN_HOME 覆盖）"; exit 1
fi
if ! command -v node >/dev/null || ! command -v npm >/dev/null; then
  echo "[错误] 未找到 Node.js / npm，请安装 Node.js 18+"; exit 1
fi

# --- 3. 首次运行自动安装前端依赖 ---
if [ ! -d frontend/node_modules ]; then
  echo "[准备] 首次运行，正在安装前端依赖..."
  (cd frontend && npm install)
fi

# --- 4. 后端放后台运行，日志写到临时文件（不污染项目目录）---
LOG_FILE="${TMPDIR:-/tmp}/warehouse-backend.log"
echo "[1/2] 正在启动后端 Spring Boot（端口 8080）..."
echo "      后端日志：$LOG_FILE"
( cd backend && "$MVN" spring-boot:run ) > "$LOG_FILE" 2>&1 &
BACKEND_PID=$!

cleanup() {
  trap - EXIT INT TERM
  echo ""
  echo "正在停止服务..."
  kill "$BACKEND_PID" 2>/dev/null || true
  # Windows 下 Maven 拉起的 Java 子进程可能残留，给出自查方式
  echo "若 8080 仍被占用：netstat -ano | findstr :8080 查到 PID 后执行 taskkill /F /PID <PID>"
}
trap cleanup EXIT INT TERM

# --- 5. 等后端就绪再开前端，避免页面一打开就报接口错误 ---
echo "[2/2] 等待后端就绪（最多 90 秒）..."
for i in $(seq 1 90); do
  if curl -s -o /dev/null http://127.0.0.1:8080/h2-console; then
    echo "      后端已就绪"
    break
  fi
  sleep 1
done

echo ""
echo "============================================"
echo " 前端页面  : http://localhost:5173"
echo " 后端接口  : http://localhost:8080"
echo " H2 控制台 : http://localhost:8080/h2-console"
echo " 默认账号  : admin / 123456"
echo " 按 Ctrl+C 停止前后端"
echo "============================================"
echo ""

# 前台运行前端，Ctrl+C 时由 trap 统一收尾
cd frontend
npm run dev
