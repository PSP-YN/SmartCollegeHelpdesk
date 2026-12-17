@echo off
cd /d "%~dp0"
if exist out rmdir /s /q out
mkdir out
dir /s /b src\*.java > sources.txt
echo Compiling all Java source files with Java 17...
javac --release 17 -Xlint:all -encoding UTF-8 -d out @sources.txt
set BUILD_RESULT=%ERRORLEVEL%
del sources.txt
if not "%BUILD_RESULT%"=="0" (
    echo Compilation failed.
    pause
    exit /b 1
)
echo Compilation successful.
if /i "%~1"=="--test" (
    java -cp out helpdesk.Main --test
) else (
    java -cp out helpdesk.Main
)
