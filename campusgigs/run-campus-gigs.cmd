@echo off
setlocal
powershell.exe -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0run-campus-gigs.ps1"
set "APP_EXIT_CODE=%ERRORLEVEL%"
echo.
pause
exit /b %APP_EXIT_CODE%
