# SkillHub 后端 —— 生产启动（Windows 服务器）
# 用法：先把 prod.env.example 复制为 prod.env 并填好，再执行  .\backend\start-prod.ps1
# Linux 服务器建议用 systemd + EnvironmentFile，见 docs/DEPLOY.md

$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot

$envFile = Join-Path $PSScriptRoot 'prod.env'
if (-not (Test-Path -LiteralPath $envFile)) {
    Write-Error '未找到 prod.env：请复制 prod.env.example 为 prod.env 并填写真实配置'
}

Get-Content -LiteralPath $envFile -Encoding UTF8 | ForEach-Object {
    $line = $_.Trim()
    if ($line -and -not $line.StartsWith('#')) {
        $idx = $line.IndexOf('=')
        if ($idx -gt 0) {
            $name = $line.Substring(0, $idx).Trim()
            $value = $line.Substring($idx + 1).Trim()
            Set-Item -Path "Env:$name" -Value $value
        }
    }
}

foreach ($required in 'DB_PASSWORD', 'CODE_PEPPER', 'SMTP_HOST') {
    $v = [Environment]::GetEnvironmentVariable($required)
    if (-not $v -or $v -like '换成*') {
        Write-Error "prod.env 缺少必填项 $required（或仍是占位符），拒绝启动"
    }
}
if ($env:DEV_MODE -eq 'true') {
    Write-Error '生产禁止 DEV_MODE=true（验证码会直接走接口返回）'
}

$jar = Join-Path $PSScriptRoot 'target\skillhub-backend.jar'
if (-not (Test-Path -LiteralPath $jar)) {
    Write-Error "未找到 $jar，请先构建：mvn package -DskipTests"
}

Write-Host "[prod] 启动后端（端口 $($env:PORT)，DEV_MODE=$($env:DEV_MODE)）"
java -jar $jar