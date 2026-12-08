@echo off
setlocal
echo ============================================================
echo   PratamaMotorJava - Build Standalone Windows EXE (jpackage)
echo ============================================================

cd /d "%~dp0"

if "%JAVA_HOME%"=="" (
    set "JAVA_HOME=C:\Program Files\Java\jdk-21"
)

echo [1/4] Membersihkan dan mem-package Maven JAR + dependencies...
call mvn clean package -DskipTests
if errorlevel 1 (
    echo [ERROR] Maven package gagal!
    exit /b 1
)

echo [2/4] Menyiapkan direktori input jpackage...
if exist "target\jpackage-input" rmdir /s /q "target\jpackage-input"
if exist "dist\PratamaMotorApp" rmdir /s /q "dist\PratamaMotorApp"
mkdir "target\jpackage-input"
mkdir "target\jpackage-input\libs"
mkdir "dist"

copy /y "target\desktop-client-1.0.0.jar" "target\jpackage-input\" >nul
xcopy /y /q "target\libs\*" "target\jpackage-input\libs\" >nul

echo [3/4] Menjalankan jpackage (JDK 21) dengan bundled JRE...
"%JAVA_HOME%\bin\jpackage.exe" ^
  --type app-image ^
  --name PratamaMotorApp ^
  --app-version 1.0.0 ^
  --vendor "Bengkel Motor Pratama Motor" ^
  --description "Sistem Bengkel & Kasir POS Pratama Motor" ^
  --input target\jpackage-input ^
  --main-jar desktop-client-1.0.0.jar ^
  --main-class com.pratamamotor.desktop.Launcher ^
  --icon "src\main\resources\app-icon.ico" ^
  --dest dist

if errorlevel 1 (
    echo [ERROR] jpackage gagal! Pastikan JDK 21 tersedia di %JAVA_HOME%.
    exit /b 1
)

echo [4/4] Menyalin config.properties eksternal ke folder aplikasi...
copy /y "src\main\resources\config.properties" "dist\PratamaMotorApp\config.properties" >nul

echo.
echo [SUKSES] Aplikasi standalone siap di:
echo   %cd%\dist\PratamaMotorApp\PratamaMotorApp.exe
echo.
endlocal
