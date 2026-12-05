@echo off
setlocal
title SMART AHORRO - Inicio unificado
cd /d "%~dp0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\start-smart-ahorro.ps1"
set "RC=%ERRORLEVEL%"
if not "%RC%"=="0" (
    echo [ERROR] El orquestador finalizo con codigo %RC%.
    pause
)
exit /b %RC%
