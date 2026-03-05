@echo off
REM Build script for DPI Engine Java
REM This script compiles and optionally runs the project

setlocal enabledelayedexpansion

set "PROJECT_DIR=%~dp0"
set "SRC_DIR=%PROJECT_DIR%src\main\java"
set "BIN_DIR=%PROJECT_DIR%bin"
set "CLASSES=%PROJECT_DIR%target\classes"

echo.
echo ╔══════════════════════════════════════════════════════════╗
echo ║         DPI Engine Java - Build Script                   ║
echo ╚══════════════════════════════════════════════════════════╝
echo.

REM Create directories
if not exist "%BIN_DIR%" mkdir "%BIN_DIR%"
if not exist "%CLASSES%" mkdir "%CLASSES%"

echo [1/3] Compiling Java files...
set "JAVA_FILES="
for /r "%SRC_DIR%" %%f in (*.java) do (
    set "JAVA_FILES=!JAVA_FILES! "%%f""
)

javac -d "%BIN_DIR%" -sourcepath "%SRC_DIR%" !JAVA_FILES!

if !errorlevel! equ 0 (
    echo [1/3] ✓ Compilation successful
) else (
    echo [1/3] ✗ Compilation failed
    exit /b 1
)

echo.
echo [2/3] Build summary:
dir /b /s "%BIN_DIR%\*.class" | find /c ":" >nul && (
    for /f %%a in ('dir /b /s "%BIN_DIR%\*.class" ^| find /c /v ""') do (
        echo        Compiled %%a class files
    )
) || echo        No class files found

echo.
echo [3/3] Ready to run!
echo.
echo Usage examples:
echo.
echo Simple version:
echo   java -cp "%BIN_DIR%" com.dpi.SimpleDPIMain input.pcap output.pcap
echo.
echo Multi-threaded version:
echo   java -cp "%BIN_DIR%" com.dpi.MultiThreadedDPIMain input.pcap output.pcap
echo.
echo With blocking rules:
echo   java -cp "%BIN_DIR%" com.dpi.SimpleDPIMain input.pcap output.pcap ^^
echo     --block-app YOUTUBE --block-domain facebook
echo.

REM Optional: Run if arguments provided
if not "%~1"=="" (
    echo Running: java -cp "%BIN_DIR%" %*
    echo.
    java -cp "%BIN_DIR%" %*
)

endlocal
