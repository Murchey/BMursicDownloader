@echo off
rem Build only the signed arm64-v8a release APK.
call "%~dp0build_release_apk.bat" arm64-v8a
exit /b %errorlevel%

