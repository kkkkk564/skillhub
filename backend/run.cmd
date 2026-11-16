@echo off
REM 启动 SkillHub 后端（连本机 MySQL）。
REM 用法: run.cmd [port]      默认端口 8000
REM 环境变量: DB_URL / DB_USER / DB_PASSWORD / SEED_ENABLED / DEV_MODE 等，见 README
setlocal
set PORT=%~1
if "%PORT%"=="" set PORT=8000
if "%DB_USER%"=="" set DB_USER=skillhub
if "%DB_PASSWORD%"=="" set DB_PASSWORD=skillhub2026

if not exist "%~dp0target\skillhub-backend.jar" (
  echo [error] target\skillhub-backend.jar 不存在，先执行: mvn -B -DskipTests package
  exit /b 1
)

java -jar "%~dp0target\skillhub-backend.jar" --server.port=%PORT%
