@echo off
chcp 65001 >nul
title PipiServer modpack update
node "%~dp0dev\pipi-launcher\tools\publish-modpack.mjs" %*
echo.
pause
