@echo off
setlocal
cd /d "%~dp0"
python "%~dp0nebulagram-mcp.py" --listen
if errorlevel 1 pause
