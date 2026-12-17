@echo off
chcp 65001 >nul
cd /d "%~dp0"
node "dev\tools\update-server-ip.mjs"
node "dev\tools\publish-server-ip.mjs"
java -Xms6G -Xmx6G -jar server.jar nogui
pause