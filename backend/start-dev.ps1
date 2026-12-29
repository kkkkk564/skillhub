# SkillHub 后端 —— 本地开发一键启动
# 用法：在 PowerShell 中执行  .\backend\start-dev.ps1
# 生产部署不要用本脚本：它开启 DEV_MODE（验证码直接返回），生产请用 start-prod.ps1 或 systemd。

$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot

# ---- 本地开发数据库（与 sql/init.sql 创建的账号一致）----
$env:DB_USER = 'skillhub'
if (-not $env:DB_PASSWORD) { $env:DB_PASSWORD = 'skillhub2026' }

# ---- 开发模式：无 SMTP 也能走通注册/登录（验证码在响应 debugCode 里）----
$env:DEV_MODE = 'true'
if (-not $env:CODE_PEPPER) { $env:CODE_PEPPER = 'skillhub-dev-pepper' }

# ---- 需要演示数据时取消注释（仅空库首次启动生效）----
# $env:SEED_ENABLED = 'true'

$jar = Join-Path $PSScriptRoot 'target\skillhub-backend.jar'
if (-not (Test-Path -LiteralPath $jar)) {
    Write-Error "未找到 $jar，请先构建：mvn package -DskipTests"
}

Write-Host "[dev] 启动后端 http://127.0.0.1:8080 （DEV_MODE=true）"
java -jar $jar