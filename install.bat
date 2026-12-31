@echo off
setlocal
chcp 65001 >nul
echo ============================================
echo   Sleep Timer para Android TV - Instalador
echo ============================================
echo.

where adb >nul 2>nul
if errorlevel 1 (
    echo [ERROR] No se encontro 'adb' en el PATH.
    echo Agrega la carpeta donde esta adb.exe (platform-tools o scrcpy) al PATH o coloca este archivo en esa misma carpeta.
    pause
    exit /b 1
)

set "APK="
if exist "%~dp0tv-sleep-timer-v2.1.0.apk" set "APK=%~dp0tv-sleep-timer-v2.1.0.apk"
if "%APK%"=="" if exist "%~dp0tv-sleep-timer.apk" set "APK=%~dp0tv-sleep-timer.apk"
if "%APK%"=="" if exist "%~dp0build\tv-sleep-timer.apk" set "APK=%~dp0build\tv-sleep-timer.apk"
if "%APK%"=="" (
    echo [ERROR] No se encontro el archivo APK.
    echo Descarga tv-sleep-timer-v2.1.0.apk desde Releases y ponelo en esta misma carpeta.
    pause
    exit /b 1
)

set /p TV_IP="Ingresa la IP de tu TV (ejemplo 192.168.1.12): "
if "%TV_IP%"=="" exit /b 1

echo.
echo Conectando a %TV_IP%:5555...
adb connect %TV_IP%:5555
if errorlevel 1 (
    echo [ERROR] No se pudo conectar al TV. Verifica la IP y que la depuracion ADB este activa.
    pause
    exit /b 1
)

echo.
set /p FREE_TKEY="Queres liberar el boton T-Channel en TVs TCL/Hitachi/RCA? (s/n): "
if /i "%FREE_TKEY%"=="s" (
    echo Deshabilitando com.tcl.partnercustomizer para el usuario 0...
    adb -s %TV_IP%:5555 shell pm uninstall -k --user 0 com.tcl.partnercustomizer
)

echo.
echo Instalando %APK%...
adb -s %TV_IP%:5555 install -r "%APK%"
if errorlevel 1 (
    echo [ERROR] Fallo la instalacion del APK.
    pause
    exit /b 1
)

echo.
echo Otorgando permisos necesarios...
adb -s %TV_IP%:5555 shell pm grant com.tvsleeptimer android.permission.WRITE_SECURE_SETTINGS
adb -s %TV_IP%:5555 shell appops set com.tvsleeptimer SYSTEM_ALERT_WINDOW allow
adb -s %TV_IP%:5555 shell settings put secure enabled_accessibility_services ""
adb -s %TV_IP%:5555 shell settings put secure accessibility_enabled 0

echo.
echo Iniciando Sleep Timer...
adb -s %TV_IP%:5555 shell am start -n com.tvsleeptimer/.MainActivity

echo.
echo Listo! Ya podes probar el boton T-Channel (o mapear otro boton a com.tvsleeptimer/.TriggerActivity).
pause
