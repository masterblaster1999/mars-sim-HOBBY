@echo off
setlocal EnableExtensions EnableDelayedExpansion

set "MVNW_DIR=%~dp0"
if "%MVNW_DIR:~-1%"=="\" set "MVNW_DIR=%MVNW_DIR:~0,-1%"
set "WRAPPER_DIR=%MVNW_DIR%\.mvn\wrapper"
set "WRAPPER_PROPS=%WRAPPER_DIR%\maven-wrapper.properties"

if not exist "%WRAPPER_PROPS%" (
  echo [ERROR] Missing Maven wrapper properties file: "%WRAPPER_PROPS%"
  exit /b 1
)

set "DIST_URL="
for /f "usebackq tokens=1* delims==" %%A in (`findstr /R /C:"^distributionUrl=" "%WRAPPER_PROPS%"`) do (
  set "DIST_URL=%%B"
)

if not defined DIST_URL (
  echo [ERROR] distributionUrl was not found in "%WRAPPER_PROPS%"
  exit /b 1
)

for %%I in ("%DIST_URL%") do set "DIST_FILE=%%~nxI"
if not defined DIST_FILE (
  echo [ERROR] Could not derive Maven distribution file name from "%DIST_URL%"
  exit /b 1
)

set "DIST_ARCHIVE=%WRAPPER_DIR%\%DIST_FILE%"
set "DIST_DIR=%DIST_FILE:-bin.zip=%"
set "MAVEN_HOME=%WRAPPER_DIR%\%DIST_DIR%"

if not exist "%WRAPPER_DIR%" (
  mkdir "%WRAPPER_DIR%"
)

if not exist "%DIST_ARCHIVE%" (
  echo [INFO] Downloading Maven distribution from:
  echo        %DIST_URL%

  set "DOWNLOAD_OK="

  where curl.exe >NUL 2>&1
  if not errorlevel 1 (
    curl.exe --noproxy "*" -fsSL "%DIST_URL%" -o "%DIST_ARCHIVE%"
    if not errorlevel 1 set "DOWNLOAD_OK=1"
  )

  if not defined DOWNLOAD_OK (
    powershell -NoLogo -NoProfile -ExecutionPolicy Bypass -Command "[Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12; [System.Net.WebRequest]::DefaultWebProxy = New-Object System.Net.WebProxy; $ProgressPreference='SilentlyContinue'; Invoke-WebRequest -UseBasicParsing '%DIST_URL%' -OutFile '%DIST_ARCHIVE%'"
    if not errorlevel 1 set "DOWNLOAD_OK=1"
  )

  if not defined DOWNLOAD_OK (
    set "DL_SRC=%WRAPPER_DIR%\MvnwDownload.java"
    set "DL_CLASS=%WRAPPER_DIR%\MvnwDownload.class"

    if exist "!DL_SRC!" (
      where javac.exe >NUL 2>&1
      if not errorlevel 1 (
        javac "!DL_SRC!"
        if not errorlevel 1 (
          java -cp "%WRAPPER_DIR%" MvnwDownload "%DIST_URL%" "%DIST_ARCHIVE%"
          if not errorlevel 1 set "DOWNLOAD_OK=1"
        )
      )
    )
  )

  if not defined DOWNLOAD_OK (
    echo [ERROR] Failed to download Maven distribution.
    exit /b 1
  )
)

if not exist "%MAVEN_HOME%\bin\mvn.cmd" (
  echo [INFO] Extracting Maven distribution...
  powershell -NoLogo -NoProfile -ExecutionPolicy Bypass -Command "Expand-Archive -Path '%DIST_ARCHIVE%' -DestinationPath '%WRAPPER_DIR%' -Force"
  if errorlevel 1 (
    echo [ERROR] Failed to extract Maven distribution archive.
    exit /b 1
  )
)

"%MAVEN_HOME%\bin\mvn.cmd" %*
exit /b %ERRORLEVEL%
