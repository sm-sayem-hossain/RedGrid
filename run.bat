@echo off
setlocal
cd /d "%~dp0"

where javac >nul 2>&1
if errorlevel 1 (
    echo JDK not found. Install JDK 17+ and add its bin folder to PATH.
    pause
    exit /b 1
)

if not exist out mkdir out

(for /r "src" %%f in (*.java) do @echo "%%f") > sources.txt
javac -encoding UTF-8 -d out @sources.txt
if errorlevel 1 (
    echo.
    echo Build failed.
    pause
    exit /b 1
)
del sources.txt >nul 2>&1

java -Dfile.encoding=UTF-8 -cp out redgrid.Main
if errorlevel 1 pause
endlocal
