# Sleep Timer para Android TV

Temporizador de apagado ultra liviano (**~18 KB**, sin anuncios, sin root, sin internet) pensado para programar el apagado automático del televisor con **un solo botón del control remoto**, sin tener que navegar por menús ni depender del mínimo de 4 horas por inactividad de Android TV.

Probado en **TCL / Hitachi UnionTV (Android TV 9)** con control remoto **RC802V** (botón **T-Channel**), pero funciona en cualquier Android TV 9+ mapeando otro botón o abriéndolo desde Apps.

![Control remoto TCL/Hitachi RC802V - Botón T-Channel](docs/remote-t-channel.jpg)

---

## Características

- **1 solo botón:** cada toque cicla el tiempo en un cartel discreto arriba a la derecha:
  `15 min → 30 min → 45 min → 60 min → 90 min → Desactivado`
- **Consulta rápida:** si ya hay un temporizador activo y el cartel está oculto, al apretar el botón te muestra cuántos minutos quedan; si volvés a apretar dentro de los 4 segundos, cambia al siguiente valor.
- **Aviso de 30 segundos con borde rojo:** cuando faltan 30 segundos para apagar, aparece un cartel con borde rojo brillante y cuenta regresiva:
  - **[Botón]**: suma `+15 min`
  - **[Atrás]**: cancela el apagado (sin cerrarte YouTube ni la app que estés mirando)
- **Sin el bug del Launcher de Android TV 9:** otras apps de remapeo mantienen el Servicio de Accesibilidad activo todo el tiempo, lo que hace que el Launcher convierta el toque simple del botón **OK** en un menú contextual (*Abrir, Mover, Quitar de favoritos...*).
  Esta app mantiene **Accesibilidad desactivada (`0`) siempre**: corre como servicio común escuchando el broadcast nativo de TCL (`tcl.sys.intent.action.TKey`) y solo activa Accesibilidad durante una fracción de segundo al llegar a 0 para suspender el TV, desactivándola enseguida de nuevo.
- **Inicio automático:** arranca sola cada vez que se reinicia el TV.
- **Limpia la pantalla:** sin emojis ni símbolos raros que algunos televisores no renderizan bien.

---

## Descarga

Descargá el APK listo para instalar desde la sección de **[Releases](../../releases/latest)** (`tv-sleep-timer-v2.1.0.apk`).

---

## Instalación

### Requisitos previos (una sola vez)

1. En tu TV, activá las **Opciones de desarrollador**:
   *Configuración → Preferencias del dispositivo → Acerca de → Compilación* (apretá **OK** 7 veces).
2. Entrá a *Opciones de desarrollador* y activá **Depuración USB / Depuración por red (ADB)**.
3. Anotá la **IP local** del TV (*Configuración → Red e Internet → tu red Wi-Fi/Ethernet*, ej. `192.168.1.12`).
4. En tu PC necesitás tener **ADB** (`platform-tools` de Android o la carpeta de `scrcpy`).

---

### Opción 1: Instalador automático en Windows (`install.bat`)

1. Descargá `tv-sleep-timer-v2.1.0.apk` desde **[Releases](../../releases/latest)** y ponelo en la misma carpeta que `install.bat`.
2. Asegurate de tener `adb.exe` en tu `PATH` (o en esa misma carpeta).
3. Ejecutá **`install.bat`**, ingresá la IP de tu TV y aceptá el aviso de autorización que aparece en la pantalla del televisor.
4. El script te pregunta si querés liberar el botón **T-Channel** (TVs TCL/Hitachi/RCA), instala el APK, otorga los permisos, deja Accesibilidad en `0` e inicia el servicio.

---

### Opción 2: Instalación manual por ADB

Conectá tu PC al TV:

```bash
adb connect 192.168.1.12:5555
```

*(Aceptá la confirmación en la pantalla del televisor.)*

#### 1. Liberar el botón T-Channel (TVs TCL / Hitachi / RCA)

El botón con la **T** dentro de un círculo emite el código propietario de TCL `4020`, que dispara el broadcast `tcl.sys.intent.action.TKey` y normalmente intenta abrir la app `com.tcl.partnercustomizer`.

Para dejarlo libre y que no abra nada extra:

```bash
adb shell pm uninstall -k --user 0 com.tcl.partnercustomizer
```

*(En algunos modelos también funciona `adb shell pm disable-user --user 0 com.tcl.partnercustomizer`.)*

Si alguna vez querés **restaurar** la app original de T-Channel:

```bash
adb shell cmd package install-existing com.tcl.partnercustomizer
```

> **Opcional:** si tampoco usás otros botones dedicados del control, podés deshabilitar sus apps (no son necesarias para Sleep Timer):
> ```bash
> adb shell pm disable-user --user 0 com.netflix.ninja
> adb shell pm disable-user --user 0 com.amazon.amazonvideo.livingroom
> ```

#### 2. Instalar la app y otorgar permisos

```bash
adb install -r tv-sleep-timer-v2.1.0.apk
adb shell pm grant com.tvsleeptimer android.permission.WRITE_SECURE_SETTINGS
adb shell appops set com.tvsleeptimer SYSTEM_ALERT_WINDOW allow
adb shell settings put secure enabled_accessibility_services ""
adb shell settings put secure accessibility_enabled 0
adb shell am start -n com.tvsleeptimer/.MainActivity
```

¿Para qué sirve cada permiso?
- `SYSTEM_ALERT_WINDOW`: mostrar el cartel discreto con el tiempo y el aviso rojo sobre cualquier app (YouTube, Flow, Twitch, launcher, etc.).
- `WRITE_SECURE_SETTINGS`: activar Accesibilidad únicamente durante un instante cuando la cuenta regresiva llega a `0` para ejecutar la suspensión de pantalla (`GLOBAL_ACTION_LOCK_SCREEN`) y desactivarla automáticamente enseguida.

---

## Cómo usar OTRO botón o controles que no sean TCL

Si tu TV no es TCL/Hitachi/RCA o preferís usar otro botón del control remoto (Netflix, YouTube, Prime Video, teclas de colores, etc.), la app incluye una actividad puente (`TriggerActivity`) y un menú en pantalla.

### Opción A: Con un remapeador de botones (Button Mapper / tvQuickActions)

Asigná el botón que quieras para que **abra la app / actividad**:

- **Componente:** `com.tvsleeptimer/.TriggerActivity` (*Sleep Timer Trigger*)
- **O acción de Intent (Activity / Broadcast):** `com.tvsleeptimer.TRIGGER`

### Opción B: Desde el menú de Apps o por ADB / Home Assistant

Podés abrir la app **Sleep Timer** desde tu lista de apps en el TV. Vas a ver tres botones directos:
- **Activar / Ciclar temporizador**
- **Probar aviso de 30 segundos**
- **Cancelar temporizador**

También podés dispararla por red desde una PC, script o automatización:

```bash
# Activar / ciclar / sumar +15 min durante el aviso
adb shell am start -n com.tvsleeptimer/.TriggerActivity

# Probar el aviso rojo de 30 segundos (arranca en 35 s)
adb shell am broadcast -a com.tvsleeptimer.TEST_WARNING

# Cancelar temporizador activo
adb shell am broadcast -a com.tvsleeptimer.CANCEL
```

---

## Compilar desde el código fuente

Necesitás **JDK 8+** (probado con JDK 21) y **Android SDK** con `platforms;android-28` y `build-tools;34.0.0`.

En PowerShell:

```powershell
$env:ANDROID_SDK_ROOT = "C:\ruta\a\tu\android-sdk"
.\build.ps1
```

El APK firmado queda en `build\tv-sleep-timer.apk`.

> **Nota técnica (JDK 21 + D8):** las clases internas en Java están declaradas como `private static final class` pasando la referencia explícita en el constructor, para evitar un bug conocido de `d8` al compilar clases anónimas con JDK 21.

---

## Licencia

Distribuido bajo licencia [MIT](LICENSE).
