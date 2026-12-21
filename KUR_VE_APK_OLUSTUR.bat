@echo off
chcp 65001 >nul
title Market Denetim — Otomatik APK Olusturucu
echo ===================================================
echo   MARKET DENETIM - OTOMATIK ANDROID APK OLUSTURUCU
echo ===================================================
echo.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0build_apk.ps1"
echo.
pause
