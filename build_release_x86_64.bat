@echo off
rem Build only the signed x86_64 release APK.
call "%~dp0build_release_apk.bat" x86_64
exit /b %errorlevel%

