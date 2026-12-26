@echo off
chcp 65001 > nul
rem Double-click after the TV restarts: turns the remapped remote buttons back on (Key Mapper Expert Mode).
"C:\Program Files\Git\bin\bash.exe" "C:/UrTV/restart-remote-buttons.sh"
pause
