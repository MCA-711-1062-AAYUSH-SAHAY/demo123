@echo off
REM Runs the server. Builds first if needed.
cd /d "%~dp0"
if not exist out call build.bat
java -cp out com.remote.server.Server
pause
