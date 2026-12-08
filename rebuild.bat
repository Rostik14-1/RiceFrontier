@echo off
cd /d "%~dp0"
call "%~dp0gradlew.bat" clean build refreshRelease
if errorlevel 1 pause
