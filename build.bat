@echo off
setlocal EnableExtensions EnableDelayedExpansion
cd /d "%~dp0"
title NetPulse Build

rem =====================================================================
rem  NetPulse - one-click Android build script for Windows
rem
rem  Usage:
rem    build.bat                       -> assembleDebug
rem    build.bat assembleDebug         -> debug APK (default)
rem    build.bat assembleRelease       -> signed release APK (auto-generates
rem                                        my-upload-key.jks + keystore.properties
rem                                        on first run)
rem    build.bat testDebugUnitTest     -> run unit tests
rem
rem  Requirements: JDK 17+ on PATH (or JAVA_HOME). The Android SDK, Gradle
rem  distribution and Gradle wrapper are bootstrapped automatically.
rem =====================================================================

set "BUILD_TASK=%~1"
if "%BUILD_TASK%"=="" set "BUILD_TASK=assembleDebug"

echo ============================================================
echo  NetPulse Android build  -  task: %BUILD_TASK%
echo ============================================================

rem ---------------------------------------------------------------
rem 1. Check Java 17+
rem ---------------------------------------------------------------
set "JAVA_BIN=java"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_BIN=%JAVA_HOME%\bin\java.exe"

"%JAVA_BIN%" -version 2>&1 | findstr /i /r "\"17\. \"21\. \"22\. \"23\. \"24\. \"25\." >nul
if errorlevel 1 (
    echo [ERROR] Java 17 or newer is required but was not found.
    echo         Install Temurin JDK 17+ and re-run this script:
    echo         https://adoptium.net/temurin/releases/?version=17
    echo         Or set JAVA_HOME to your JDK installation folder.
    exit /b 1
)
echo [OK] Java found.

rem ---------------------------------------------------------------
rem 2. Locate / bootstrap the Android SDK
rem ---------------------------------------------------------------
set "SDK_DIR="
if defined ANDROID_HOME set "SDK_DIR=%ANDROID_HOME%"
if not defined SDK_DIR if defined ANDROID_SDK_ROOT set "SDK_DIR=%ANDROID_SDK_ROOT%"
if not defined SDK_DIR set "SDK_DIR=%LOCALAPPDATA%\Android\Sdk"

if not exist "%SDK_DIR%" (
    echo [INFO] Android SDK not found at "%SDK_DIR%". Downloading command line tools...
    powershell -NoProfile -Command "Invoke-WebRequest -Uri 'https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip' -OutFile '%TEMP%\cmdline-tools.zip'" || (
        echo [ERROR] Failed to download Android command line tools. Check your internet connection.
        exit /b 1
    )
    powershell -NoProfile -Command "Expand-Archive -Force '%TEMP%\cmdline-tools.zip' '%TEMP%\cmdline-tools-extract'"
    mkdir "%SDK_DIR%\cmdline-tools" 2>nul
    move /y "%TEMP%\cmdline-tools-extract\cmdline-tools" "%SDK_DIR%\cmdline-tools\latest" >nul 2>&1
) else (
    echo [OK] Android SDK found at "%SDK_DIR%"
)

set "SDKMANAGER=%SDK_DIR%\cmdline-tools\latest\bin\sdkmanager.bat"
if not exist "%SDKMANAGER%" (
    echo [ERROR] sdkmanager.bat not found at "%SDKMANAGER%".
    echo         Install Android Studio or the command line tools manually, then set ANDROID_HOME.
    exit /b 1
)

rem Install missing SDK pieces (platform 36, build-tools 36, platform-tools)
if not exist "%SDK_DIR%\platforms\android-36\android.jar" (
    echo [INFO] Installing Android platform 36 / build-tools (first run, please wait)...
    echo y| call "%SDKMANAGER%" --licenses >nul 2>&1
    call "%SDKMANAGER%" "platform-tools" "platforms;android-36" "build-tools;36.0.0"
) else (
    echo [OK] Android platform 36 is installed.
)

rem ---------------------------------------------------------------
rem 3. Write local.properties so AGP can find the SDK
rem ---------------------------------------------------------------
set "SDK_FW=%SDK_DIR:\=/%"
if not exist "local.properties" (
    >local.properties echo sdk.dir=%SDK_FW%
    echo [OK] Created local.properties ^(sdk.dir=%SDK_FW%^)
)

rem ---------------------------------------------------------------
rem 4. Release keystore (only when building release)
rem ---------------------------------------------------------------
if /I "%BUILD_TASK%"=="assembleRelease" (
    if not exist "keystore.properties" (
        if not exist "my-upload-key.jks" (
            echo [INFO] Generating release keystore my-upload-key.jks ...
            rem Use a per-user password below; stored locally in keystore.properties (git-ignored).
            keytool -genkeypair -v -keystore my-upload-key.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000 -storepass NetPulse2026 -keypass NetPulse2026 -dname "CN=NetPulse, OU=Dev, O=NetPulse, L=Tehran, C=IR" || (
                echo [ERROR] keytool failed. Make sure JDK bin is on PATH or JAVA_HOME is set.
                exit /b 1
            )
        )
        >keystore.properties echo storeFile=my-upload-key.jks
        >>keystore.properties echo storePassword=NetPulse2026
        >>keystore.properties echo keyAlias=upload
        >>keystore.properties echo keyPassword=NetPulse2026
        echo [OK] Created keystore.properties
    )
)

rem ---------------------------------------------------------------
rem 5. Bootstrap Gradle (downloads Gradle 9.1.0 once) and generate wrapper
rem ---------------------------------------------------------------
set "GRADLE_DIR=%USERPROFILE%\.gradle-dist\gradle-9.1.0"
set "GRADLE_BAT=%GRADLE_DIR%\bin\gradle.bat"

if not exist "%GRADLE_BAT%" (
    echo [INFO] Downloading Gradle 9.1.0 (first run, please wait)...
    powershell -NoProfile -Command "Invoke-WebRequest -Uri 'https://services.gradle.org/distributions/gradle-9.1.0-bin.zip' -OutFile '%TEMP%\gradle-9.1.0-bin.zip'" || (
        echo [ERROR] Failed to download Gradle. Check your internet connection.
        exit /b 1
    )
    powershell -NoProfile -Command "Expand-Archive -Force '%TEMP%\gradle-9.1.0-bin.zip' '%USERPROFILE%\.gradle-dist'"
    if not exist "%GRADLE_BAT%" (
        echo [ERROR] Gradle extraction failed.
        exit /b 1
    )
)
echo [OK] Gradle bootstrap found.

rem Generate the project wrapper (gradlew.bat + gradle-wrapper.jar) if missing
if not exist "gradlew.bat" (
    echo [INFO] Generating Gradle wrapper...
    call "%GRADLE_BAT%" wrapper --gradle-version 9.1.0 --distribution-type bin --no-daemon
)

rem ---------------------------------------------------------------
rem 6. Build
rem ---------------------------------------------------------------
echo [INFO] Running build task: %BUILD_TASK%
call "gradlew.bat" %BUILD_TASK% --no-daemon
if errorlevel 1 (
    echo.
    echo [FAILED] Build finished with errors. See log above.
    exit /b 1
)

rem ---------------------------------------------------------------
rem 7. Collect the APK
rem ---------------------------------------------------------------
set "APK_SRC=app\build\outputs\apk"
if exist "apk" rmdir /s /q apk
mkdir apk 2>nul

if /I "%BUILD_TASK%"=="assembleDebug" (
    if exist "%APK_SRC%\debug\app-debug.apk" (
        copy /y "%APK_SRC%\debug\app-debug.apk" "apk\NetPulse-debug.apk" >nul
        echo [OK] APK copied to apk\NetPulse-debug.apk
    ) else (
        echo [WARN] APK not found at %APK_SRC%\debug\app-debug.apk
    )
)
if /I "%BUILD_TASK%"=="assembleRelease" (
    if exist "%APK_SRC%\release\app-release.apk" (
        copy /y "%APK_SRC%\release\app-release.apk" "apk\NetPulse-release.apk" >nul
        echo [OK] APK copied to apk\NetPulse-release.apk
    ) else (
        echo [WARN] APK not found at %APK_SRC%\release\app-release.apk
    )
)

echo.
echo ============================================================
echo  Build finished successfully: %BUILD_TASK%
echo ============================================================
exit /b 0
