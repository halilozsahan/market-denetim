@echo off
chcp 65001 >nul
title GitHub'a Yukle ve APK Derle
cd /d "%~dp0"
echo ============================================
echo   MARKET DENETIM - GITHUB YUKLEME
echo ============================================
echo.
echo GitHub giris penceresi acilirsa tarayicidan onaylayin...
echo.
git push -u origin main
echo.
if %errorlevel%==0 (
    echo BASARILI! Simdi GitHub deponuzda Actions sekmesini acin.
) else (
    echo Yukleme sirasinda bir hata olustu. Yukaridaki mesaji kontrol edin.
)
echo.
pause
