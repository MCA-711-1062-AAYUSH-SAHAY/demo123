@echo off
REM Compiles the server into .\out
cd /d "%~dp0"
if exist out rmdir /s /q out
mkdir out
javac -d out src\com\remote\server\*.java
if errorlevel 1 (
  echo Build failed.
  exit /b 1
)
echo Built -^> %cd%\out
