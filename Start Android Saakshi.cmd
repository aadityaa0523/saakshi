@echo off
setlocal
cd /d "%~dp0"
set "ANDROID_HOME=%CD%\.gradle\tools\cli"
set "ANDROID_SDK_ROOT=%ANDROID_HOME%"
set "ANDROID_AVD_HOME=%CD%\.gradle\avds"
set "ADB=%ANDROID_HOME%\platform-tools\adb.exe"
set "EMU=%ANDROID_HOME%\emulator\emulator.exe"
set "APK=app\build\outputs\apk\debug\app-debug.apk"
if not exist "%APK%" set "APK=build\phone-first-1.6\Saakshi-arm64-debug.apk"
set "ACTIVITY=app.saakshi/.MainActivity"
if /i "%~1"=="drill" (
  set "APK=drill\build\outputs\apk\debug\drill-debug.apk"
  if not exist "drill\build\outputs\apk\debug\drill-debug.apk" set "APK=build\phone-first-1.6\Saakshi-Drill.apk"
  set "ACTIVITY=app.saakshi.drill/.DrillActivity"
)
if not exist "%EMU%" goto missing
if not exist "%ADB%" goto missing
if not exist "%ANDROID_AVD_HOME%\SaakshiLab.ini" goto missing
if not exist "%APK%" goto missing
"%ADB%" devices | findstr /b /c:"emulator-5580" >nul
if not errorlevel 1 goto waitboot
echo Opening SaakshiLab. The first boot may take a few minutes.
start "SaakshiLab" "%EMU%" -avd SaakshiLab -port 5580 -no-audio -no-boot-anim -no-snapshot -gpu swiftshader -memory 1536 -cores 2 -camera-front none -camera-back none -no-metrics -no-skin
:waitboot
for /l %%i in (1,1,120) do (
 "%ADB%" -s emulator-5580 shell getprop sys.boot_completed 2>nul | findstr /b /c:"1" >nul
 if not errorlevel 1 goto ready
 timeout /t 3 /nobreak >nul
)
echo Android has not finished booting.
goto fail
:ready
"%ADB%" -s emulator-5580 emu avd name | findstr /x /c:"SaakshiLab" >nul
if errorlevel 1 (
 echo Another virtual phone is using this port. No changes made.
 goto fail
)
"%ADB%" -s emulator-5580 install -r "%APK%"
if errorlevel 1 goto fail
"%ADB%" -s emulator-5580 shell am start -W -n %ACTIVITY%
if errorlevel 1 goto fail
exit /b 0
:missing
echo This launcher uses the project-local Android SDK, SaakshiLab device and APK.
echo See README.md for build instructions. Start Saakshi.cmd runs the browser drill.
:fail
pause
exit /b 1
