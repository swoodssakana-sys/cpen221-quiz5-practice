@echo off
rem Runs the hidden tests for one mock.
rem   run 1              test your code in mock1-*\src
rem   run 1 --solution   test the model solution instead
setlocal
cd /d "%~dp0"
if "%~1"=="" (echo usage: run ^<mock number 1-5^> [--solution] & exit /b 2)
set "DIR="
for /d %%D in (mock%~1-*) do set "DIR=%%D"
if not defined DIR (echo no folder mock%~1-* & exit /b 2)
set "OUT=build\mock%~1"
if exist "%OUT%" rmdir /s /q "%OUT%"
mkdir "%OUT%\src"
copy /y "%DIR%\src\*.java" "%OUT%\src\" >nul
if "%~2"=="--solution" (
  copy /y "%DIR%\solution\*.java" "%OUT%\src\" >nul
  echo ^(testing the model solution^)
)
for %%F in ("%DIR%\solution\*.java") do set "MAIN=%%~nxF"
javac -encoding UTF-8 -d "%OUT%\classes" -sourcepath "common;%OUT%\src;%DIR%\tests" "%DIR%\tests\GradingTests.java"
if errorlevel 1 exit /b 1
java -cp "%OUT%\classes" GradingTests "%OUT%\src\%MAIN%"
