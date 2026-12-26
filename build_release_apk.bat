@echo off
setlocal EnableExtensions
cd /d "%~dp0"

echo [BMusicDownloader] Building signed release APK...
if not exist "signing\bmursic-public.keystore" (
  echo Missing public keystore: signing\bmursic-public.keystore
  exit /b 1
)

call "gradlew.bat" :app:assembleRelease --console=plain
if errorlevel 1 (
  echo Release build failed.
  exit /b 1
)

set "APK=app\build\outputs\apk\release\app-release.apk"
if not exist "%APK%" (
  echo Expected APK not found: %APK%
  exit /b 1
)
if not exist "dist" mkdir "dist"
set "OUTPUT=dist\BMusicDownloader-release.apk"
copy /Y "%APK%" "%OUTPUT%" >NUL
if errorlevel 1 (
  echo Could not copy APK to dist.
  exit /b 1
)

echo.
echo Release APK: %CD%\%OUTPUT%
for %%F in ("%OUTPUT%") do echo Size: %%~zF bytes
powershell -NoProfile -Command "Write-Host ('SHA-256: ' + (Get-FileHash -Algorithm SHA256 -LiteralPath '%OUTPUT%').Hash)"
echo.
echo The signing key is public. It does not prove where this APK came from.
endlocal
exit /b 0

