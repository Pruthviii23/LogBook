@echo off
rem Builds the Logbook app and, if your phone is plugged in with USB debugging on, installs it.
rem The finished APK is always copied to the dist folder.
setlocal
cd /d "%~dp0"

if not exist local.properties (
  if exist "%LOCALAPPDATA%\Android\Sdk" (
    echo sdk.dir=%LOCALAPPDATA:\=/%/Android/Sdk> local.properties
  ) else (
    echo Android SDK not found. Install Android Studio once, or set sdk.dir in local.properties.
    pause & exit /b 1
  )
)

echo Building Logbook...
call "%~dp0gradlew.bat" assembleRelease --console=plain -q
if errorlevel 1 ( echo Build failed. & pause & exit /b 1 )

if not exist dist mkdir dist
copy /y app\build\outputs\apk\release\app-release.apk dist\Logbook.apk >nul
echo.
echo Done: %cd%\dist\Logbook.apk

set ADB=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe
if exist "%ADB%" (
  "%ADB%" get-state 1>nul 2>nul
  if not errorlevel 1 (
    echo Phone found. Installing...
    "%ADB%" install -r dist\Logbook.apk
  ) else (
    echo No phone connected. Copy dist\Logbook.apk to your phone and open it to install.
  )
)
pause
