# Jellyfin Android Client

Cliente nativo personal de **Jellyfin** para **Android** y **Fire TV Stick / Android TV**, construido en **Kotlin + Jetpack Compose + Material 3** con interfaz oscura estilo Netflix, doble motor de reproducción (**Media3/ExoPlayer** y **libmpv**), descargas offline con sincronización y actualizaciones automáticas vía GitHub Releases.

---

## Características principales

### Interfaz adaptativa (Móvil y TV)
- **Móvil:** tema oscuro (`#000000` / `#141414` / `#E50914`), *billboard* en Inicio, *Seguir viendo*, *Siguiente episodio*, *Mis favoritos*, *Añadido recientemente*, barra de navegación inferior y *pull-to-refresh*.
- **TV (Fire TV Stick / Android TV):** navegación lateral (Rail), cuadrículas optimizadas para mando D-Pad, foco visual y acciones con `DPAD_CENTER` / `ENTER` (`ui/tv/`).
- **Búsqueda avanzada:** filtros por *Películas*, *Series*, *Colecciones (BoxSets)* y *Playlists*.
- **Detalle completo:** reparto (con deduplicación de actores), similares, temporadas, episodios, estado visto/favorito y botón **Marcar temp. vista**.

### Doble motor de reproducción
- **ExoPlayer (Media3 1.5.1)** *(por defecto)*:
  - *Direct Play* y *HLS 1080p* con cambio automático y selector de bitrate.
  - Subtítulos externos/integrados/offline con tamaño y fondo personalizables.
  - Velocidad `0.75x–2.0x`, *Saltar intro/créditos/resumen*, *Auto-next* (5s), lista de episodios.
  - **Picture-in-Picture (PiP)** automático en móvil con controles (`-10s`, Play/Pausa, `+10s`).
  - Selector de decodificador **`HW` / `SW`** y `setEnableDecoderFallback(true)`.
- **`libmpv` (`dev.jdtech.mpv:libmpv:1.0.0`, FFmpeg integrado)**:
  - Disponible mediante el botón **`MPV`** en el reproductor o como motor por defecto en **Cuenta → Usar libmpv por defecto**.
  - Ideal para archivos **MKV difíciles, H.264 10-bit (Hi10P), ASS/SSA, DTS/TrueHD** o dispositivos cuyo decodificador por hardware rechaza ciertos perfiles (ej. Google Tensor `GC2_Dec`).
  - Selectores de audio y subtítulos, progreso a Jellyfin y offline, *Anterior / Episodios / Siguiente / Auto-next*, *Skip Intro/Outro*, velocidad, PiP, gestos táctiles (doble toque `±10s`, brillo y volumen) y mando D-Pad.

### Conectividad, Offline y Autoactualización
- **Autodescubrimiento local (UDP 7359)** en la pantalla de login.
- **Doble URL (LAN + Tailscale / Externa):** cambio automático a la URL de respaldo si falla la activa, indicador de red y test de latencia (`ms`) desde **Cuenta**.
- **Descargas offline:** películas, episodios y temporadas completas con progreso real (`%`), subtítulos locales, gestión dedicada, opción **solo Wi-Fi**, **autolimpieza al terminar de ver**, sincronización de progreso y cola offline para acciones de *visto* y *favorito*.
- **Sin flash de login offline:** entra directo al contenido descargado si ya hay sesión guardada.
- **Autoactualizador in-app:** comprobación silenciosa al arrancar (punto rojo en **Cuenta**) y descarga/instalación desde GitHub Releases con notas de versión.

---

## Instalación

1. Descarga el último `app-release.apk` firmado desde la pestaña **[Releases](https://github.com/cgutierrez98/jellyfin-android/releases/latest)**.
2. Instálalo en tu móvil o Fire TV Stick (por ejemplo con `adb install -r app-release.apk`).
3. Las siguientes actualizaciones se pueden descargar e instalar directamente desde **Cuenta → Buscar actualizaciones**.

> **Nota para Fire TV Stick Lite:** la app incluye las ABIs `arm64-v8a` (móviles modernos) y `armeabi-v7a` (Fire TV Stick). Para vídeos 4K en Fire TV Stick Lite, activa **Cuenta → Preferir HLS (1080p)**.

---

## Compilación y firma local

### Requisitos
- Android Studio / JDK 17+
- Android SDK (`compileSdk = 36`, `minSdk = 26`, `targetSdk = 36`)

### Configurar firma release
Copia el archivo de ejemplo y complétalo con tu keystore (estos archivos están ignorados en `.gitignore`):

```bash
cp keystore.properties.example keystore.properties
```

```properties
storeFile=release.jks
storePassword=TU_PASSWORD
keyAlias=jellyfin
keyPassword=TU_KEY_PASSWORD
```

### Tests y APK release

```bash
./gradlew testDebugUnitTest assembleRelease --no-daemon
```

El APK firmado y optimizado con R8 se genera en:

```text
app/build/outputs/apk/release/app-release.apk
```

---

## CI/CD y Releases automáticas

El workflow [`.github/workflows/release.yml`](.github/workflows/release.yml) se ejecuta al subir un tag `v*` (o manualmente desde `workflow_dispatch`):

1. Decodifica el keystore desde los secrets del repositorio:
   - `KEYSTORE_BASE64`
   - `KEYSTORE_PASSWORD`
   - `KEY_ALIAS`
   - `KEY_PASSWORD`
2. Ejecuta `./gradlew testDebugUnitTest --no-daemon`.
3. Compila y firma `./gradlew assembleRelease --no-daemon`.
4. Elimina los archivos de firma del runner (`if: always()`).
5. Publica la GitHub Release con el `app-release.apk` adjunto y notas generadas automáticamente.

Para publicar una nueva versión:

1. Incrementa `versionCode` y `versionName` en `app/build.gradle.kts`.
2. Haz commit y push a `master`.
3. Crea y sube el tag:

```bash
git tag -a v1.0.x -m "v1.0.x - Descripción"
git push origin v1.0.x
```

---

## Estructura del proyecto

```text
app/src/main/java/com/carlos/jellyfinclient/
├── data/
│   ├── api/         # Retrofit API, DTOs, AuthHeaderInterceptor, UrlUtils, ServerDiscovery
│   ├── local/       # SessionStore (DataStore), OfflineDownloadsManager + cola offline
│   ├── repository/  # JellyfinRepository (fallback LAN/Tailscale, ping, caché API)
│   └── update/      # AppUpdater + AppUpdateState (GitHub Releases)
├── ui/
│   ├── account/     # Cuenta, ajustes, red/latencia, caché y actualizaciones
│   ├── detail/      # Detalle, descargas, reparto, similares, marcar temporada vista
│   ├── downloads/   # Gestión y reproducción offline
│   ├── home/        # Inicio estilo Netflix + fallback offline
│   ├── libraries/   # Bibliotecas paginadas con orden/filtros
│   ├── login/       # Login con autodescubrimiento UDP
│   ├── navigation/  # JellyfinNavHost y splash inicial
│   ├── player/      # PlayerScreen (ExoPlayer) + MpvPlayerScreen (libmpv)
│   ├── search/      # Búsqueda con filtros (incluye Colecciones y Playlists)
│   ├── theme/       # Paleta y tipografía Netflix dark
│   └── tv/          # UI dedicada para Fire TV / Android TV
└── MainActivity.kt  # Enrutado automático TV vs móvil y PiP
```

---

## Tecnologías

- Kotlin, Jetpack Compose, Material 3, Navigation Compose
- Media3 (ExoPlayer + HLS) y `libmpv` (`dev.jdtech.mpv:libmpv:1.0.0`)
- Retrofit 2, OkHttp 4, kotlinx.serialization
- Coil 3, DataStore Preferences
- JUnit, kotlinx-coroutines-test, MockWebServer
