@echo off
set "APP_EXE=%~dp0out\exe\Mars Sim\Mars Sim.exe"
if not exist "%APP_EXE%" (
  echo [ERROR] EXE not found at "%APP_EXE%".
  echo Run: powershell -ExecutionPolicy Bypass -File "%~dp0dev.ps1" -Task package-exe
  exit /b 1
)
start "" "%APP_EXE%" %*
