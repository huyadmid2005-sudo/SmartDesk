@echo off
cd /d "%~dp0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0Start-SmartDesk.ps1"
if errorlevel 1 echo Startup failed. Review the messages above.
pause
