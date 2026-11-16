@echo off
setlocal
rem ---- Install a built APK onto a USB-connected phone ------------------------
rem Usage:  install.cmd [apkPath] [package/.Activity]
rem   install.cmd                -> installs hello/app-debug.apk and launches it
set "ROOT=%~dp0"
if "%ROOT:~-1%"=="\" set "ROOT=%ROOT:~0,-1%"
set "ADB=D:\Androidsdk\platform-tools\adb.exe"

set "APK=%~1"
if "%APK%"=="" set "APK=%ROOT%\project\hello\app\build\outputs\apk\debug\app-debug.apk"
set "COMP=%~2"
if "%COMP%"=="" set "COMP=com.example.hello/.MainActivity"

if not exist "%ADB%" (
  echo [error] adb not found at %ADB%
  exit /b 1
)
if not exist "%APK%" (
  echo [error] apk not found: %APK%
  echo         run build.cmd first
  exit /b 1
)

echo [adb] devices:
"%ADB%" devices
echo.
echo [adb] installing %APK%
"%ADB%" install -r -t "%APK%"
if errorlevel 1 (
  echo [error] install failed. Checklist:
  echo   1^) phone unlocked and "USB debugging" enabled
  echo   2^) "Allow USB debugging" prompt accepted on the phone
  echo   3^) adb devices shows the serial above, state "device" not "unauthorized"
  echo   4^) try a data-capable USB cable / another port ^(USB 2.0 often safer^)
  exit /b 1
)

echo [adb] launching %COMP%
"%ADB%" shell am start -n "%COMP%"
endlocal & exit /b 0
