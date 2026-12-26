@echo off
setlocal EnableExtensions EnableDelayedExpansion
cd /d "%~dp0"

rem Usage: build_release_apk.bat [arm64-v8a | x86_64 | all]
rem No argument (or "all") builds two separate signed release APKs, one per ABI.
set "ABI_ARG=%~1"
if "%ABI_ARG%"=="" set "ABI_ARG=all"
if /I "%ABI_ARG%"=="both" set "ABI_ARG=all"

if /I "%ABI_ARG%"=="all" (
  set "ABIS=arm64-v8a x86_64"
) else if /I "%ABI_ARG%"=="arm64-v8a" (
  set "ABIS=arm64-v8a"
) else if /I "%ABI_ARG%"=="x86_64" (
  set "ABIS=x86_64"
) else (
  echo Usage: %~nx0 [arm64-v8a ^| x86_64 ^| all]
  echo   no argument or all: build separate arm64-v8a and x86_64 APKs
  exit /b 2
)

if not exist "signing\bmursic-public.keystore" (
  echo Missing public keystore: signing\bmursic-public.keystore
  exit /b 1
)

set "VERSION="
for /f "tokens=1,* delims==" %%A in ('findstr /b "APP_VERSION_NAME=" gradle.properties') do set "VERSION=%%B"
if "%VERSION%"=="" (
  echo APP_VERSION_NAME was not found in gradle.properties
  exit /b 1
)

if not exist "dist" mkdir "dist"
echo [BMusicDownloader] Building ABI-specific signed release APK^(s^): %ABIS%

for %%A in (%ABIS%) do (
  echo.
  echo [BMusicDownloader] === ABI %%A ===
  call "gradlew.bat" :app:assembleRelease -Pabi=%%A --console=plain
  if errorlevel 1 (
    echo Release build failed for ABI %%A.
    exit /b 1
  )

  set "APK=app\build\outputs\apk\release\app-release.apk"
  if not exist "!APK!" (
    echo Expected APK not found after %%A build: !APK!
    exit /b 1
  )

  set "OUTPUT=dist\BMusicDownloader-%%A-release-%VERSION%.apk"
  copy /Y "!APK!" "!OUTPUT!" >NUL
  if errorlevel 1 (
    echo Could not copy APK to !OUTPUT!.
    exit /b 1
  )

  for %%F in ("!OUTPUT!") do echo Release APK: %%~nxF - %%~zF bytes
  powershell -NoProfile -Command "Write-Host ('SHA-256: ' + (Get-FileHash -Algorithm SHA256 -LiteralPath '!OUTPUT!').Hash)"
  if errorlevel 1 (
    echo Could not compute SHA-256 for !OUTPUT!.
    exit /b 1
  )
)

echo.
echo Done. APKs are in %CD%\dist
echo The signing key is public. It does not prove where an APK came from.
endlocal
exit /b 0
