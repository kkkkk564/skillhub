@echo off
setlocal
rem ---- Android build helper -------------------------------------------------
rem Usage:  build.cmd [task] [projectDir]
rem   build.cmd                      -> assembleDebug of project\hello
rem   build.cmd assembleDebug hello   -> same
rem All caches are forced onto D: (see android-env\README.md)
set "ROOT=%~dp0"
if "%ROOT:~-1%"=="\" set "ROOT=%ROOT:~0,-1%"

set "GRADLE_USER_HOME=%ROOT%\gradle-home"
set "ANDROID_USER_HOME=%ROOT%\user-home"
if not defined ANDROID_HOME set "ANDROID_HOME=D:\Androidsdk"
if not defined JAVA_HOME set "JAVA_HOME=D:\an2\Installation Package\JDK"

set "TASK=%~1"
if "%TASK%"=="" set "TASK=assembleDebug"
set "PROJECT=%~2"
if "%PROJECT%"=="" set "PROJECT=hello"

echo [env] GRADLE_USER_HOME=%GRADLE_USER_HOME%
echo [env] ANDROID_USER_HOME=%ANDROID_USER_HOME%
echo [env] ANDROID_HOME=%ANDROID_HOME%
echo [run] %TASK% in project\%PROJECT%
echo.

cd /d "%ROOT%\project\%PROJECT%"
call "%ROOT%\gradle-8.14.3\bin\gradle.bat" %TASK% --console=plain
set "RC=%ERRORLEVEL%"
cd /d "%ROOT%"
endlocal & exit /b %RC%
