@echo off
setlocal
set GRADLE_VERSION=8.9
set GRADLE_HOME_DIR=%USERPROFILE%\.gradle\auramusic-gradle\gradle-%GRADLE_VERSION%
if exist "%GRADLE_HOME_DIR%\bin\gradle.bat" goto run_gradle
if not exist "%USERPROFILE%\.gradle\auramusic-gradle" mkdir "%USERPROFILE%\.gradle\auramusic-gradle"
set ZIP=%USERPROFILE%\.gradle\auramusic-gradle\gradle-%GRADLE_VERSION%-bin.zip
if not exist "%ZIP%" powershell -NoProfile -Command "Invoke-WebRequest -Uri 'https://services.gradle.org/distributions/gradle-%GRADLE_VERSION%-bin.zip' -OutFile '%ZIP%'"
powershell -NoProfile -Command "Expand-Archive -Force '%ZIP%' '%USERPROFILE%\.gradle\auramusic-gradle'"
:run_gradle
"%GRADLE_HOME_DIR%\bin\gradle.bat" -p "%~dp0" %*
