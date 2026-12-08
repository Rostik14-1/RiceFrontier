@echo off
setlocal
cd /d "%~dp0"
set "rice_previous_code_page="
for /f "tokens=2 delims=:" %%C in ('chcp') do set "rice_previous_code_page=%%C"
chcp 65001 >nul
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "RiceFrontier.jar;tests\checks.jar;tests\lib\*" org.junit.runner.JUnitCore fields.GameTest
set "rice_exit_code=%errorlevel%"
if defined rice_previous_code_page chcp %rice_previous_code_page% >nul
pause
exit /b %rice_exit_code%
