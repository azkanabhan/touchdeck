@echo off
setlocal enabledelayedexpansion

set "MAVEN_URL=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.9/apache-maven-3.9.9-bin.zip"
set "WRAPPER_DIR=%USERPROFILE%\.m2\wrapper\dists\apache-maven-3.9.9"
set "MAVEN_HOME=%WRAPPER_DIR%\apache-maven-3.9.9"
set "MAVEN_ZIP=%WRAPPER_DIR%\apache-maven-3.9.9-bin.zip"

if not exist "%MAVEN_HOME%\bin\mvn.cmd" (
    echo Downloading Apache Maven 3.9.9...
    if not exist "%WRAPPER_DIR%" mkdir "%WRAPPER_DIR%"
    powershell -NoProfile -ExecutionPolicy Bypass -Command "[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12; Invoke-WebRequest -Uri '%MAVEN_URL%' -OutFile '%MAVEN_ZIP%'"
    if errorlevel 1 (
        echo Failed to download Apache Maven.
        exit /b 1
    )
    tar -xf "%MAVEN_ZIP%" -C "%WRAPPER_DIR%"
    if errorlevel 1 (
        echo Failed to extract Apache Maven.
        exit /b 1
    )
    del "%MAVEN_ZIP%"
)

call "%MAVEN_HOME%\bin\mvn.cmd" %*
exit /b %ERRORLEVEL%
