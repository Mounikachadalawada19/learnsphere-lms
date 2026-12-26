@echo off
cd /d "%~dp0"
javac -encoding UTF-8 -d out src\lms\*.java
if errorlevel 1 (echo Please install JDK 17 or newer and add it to PATH & pause & exit /b 1)
start "" http://localhost:8080
java -cp out lms.Main
pause
