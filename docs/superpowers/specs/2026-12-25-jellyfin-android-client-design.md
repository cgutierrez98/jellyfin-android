# Cliente Nativo Android para Jellyfin — Diseño (MVP)

**Fecha:** 2026-12-25  
**Ubicación del proyecto:** `C:\Users\carlo\.gemini\antigravity\scratch\jellyfin-android`  
**Package / applicationId:** `com.carlos.jellyfinclient` (decisión del asistente)

## 1. Intención y por qué
Construir un cliente nativo, rápido y limpio para Android (móvil y tablet) que se conecte a un servidor Jellyfin propio para explorar bibliotecas, buscar contenido y reproducir vídeo con seguimiento de progreso, evitando la complejidad y el peso de un SDK completo o funciones que no se necesitan en un MVP.

## 2. Objetivos, no-objetivos y anti-objetivos
### Objetivos (MVP)
- Conexión y autenticación por URL del servidor + usuario/contraseña (`POST /Users/AuthenticateByName`).
- Persistencia segura de la sesión (URL, `AccessToken`, `UserId`, `DeviceId`, nombre de usuario) usando `DataStore Preferences` (permitiendo cerrar sesión / cambiar de servidor).
- Pantalla **Inicio**: secciones *Continuar viendo* (`Resume`) y *Añadido recientemente* (`Latest`).
- Pantalla **Bibliotecas**: listado de colecciones del usuario (Películas, Series, etc.) y cuadrícula de ítems de cada biblioteca con paginación básica.
- Pantalla **Detalle**: carátula/backdrop, título, año, duración, calificación, sinopsis, botón *Reproducir / Reanudar*, marcar como visto/no visto, y para series el listado de temporadas y episodios.
- Pantalla **Búsqueda**: búsqueda por texto con debounce sobre el catálogo del servidor.
- **Reproductor Media3 (ExoPlayer)**:
  - Reproducción por *Direct Play* (stream HTTP directo con `static=true` y `api_key`).
  - *Fallback* automático a **HLS transcodificado** (`/Videos/{id}/master.m3u8`) si el formato no es reproducible directamente o si el usuario elige cambiar calidad.
  - Selector de pistas de audio y subtítulos.
  - Controles táctiles (play/pause, adelantar/retroceder 10 s, barra de progreso, bloqueo/pantalla completa, orientación horizontal automática en reproducción).
  - Reporte de progreso al servidor (`/Sessions/Playing`, `/Sessions/Playing/Progress`, `/Sessions/Playing/Stopped`).
- Soporte HTTP y HTTPS (para servidores locales en LAN tipo `http://192.168.1.x:8096`).

### No-objetivos (fuera del MVP)
- Android TV / Leanback / navegación con D-pad.
- Descargas offline y gestión de almacenamiento local.
- Chromecast / DLNA.
- Música, libros o TV en vivo (Live TV / DVR).
- Gestión de múltiples servidores simultáneos o cambio rápido de perfil (solo un servidor/sesión activa con logout).
- Decodificadores nativos adicionales (`libmpv` o extensión FFmpeg compilada).

### Anti-objetivos
- No hardcodear credenciales ni URLs de servidor en el código.
- No bloquear el hilo principal con llamadas de red o parseo JSON.
- No usar dependencias pesadas innecesarias (ni `jellyfin-sdk-kotlin` ni frameworks multiplataforma).

## 3. Restricciones técnicas
- **Plataforma:** Android nativo (`minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`).
- **Lenguaje y UI:** Kotlin + Jetpack Compose + Material 3 (tema oscuro por defecto).
- **Red y serialización:** OkHttp + Retrofit + `kotlinx.serialization`.
- **Imágenes:** Coil (`coil-compose` + `coil-network-okhttp`).
- **Reproducción:** AndroidX Media3 (`media3-exoplayer`, `media3-exoplayer-hls`, `media3-ui`, `media3-common`).
- **Navegación:** AndroidX Navigation Compose.
- **Persistencia:** AndroidX DataStore Preferences.
- **Entorno local:** Android SDK en `C:\Users\carlo\AppData\Local\Android\Sdk` (plataformas `android-34` a `android-37.0`), JDK 25 / Android Studio JBR.

## 4. Enfoques considerados
| Enfoque | Pros | Contras | Decisión |
| :--- | :--- | :--- | :--- |
| **A. API REST directa (Retrofit/OkHttp + Kotlinx Serialization) + Media3** | Ligero, compilación rápida, control total de DTOs/headers y sin fricción de versiones con SDKs externos. | DTOs mantenidos manualmente para los endpoints usados. | **Elegido por el usuario** |
| **B. `jellyfin-sdk-kotlin` oficial + Media3** | Endpoints y modelos predefinidos por Jellyfin. | Dependencia más pesada y más sensible a versiones de Kotlin/Gradle/Server. | Descartado |

## 5. Arquitectura y flujo de datos
```text
app/src/main/java/com/carlos/jellyfinclient/
├── data/
│   ├── api/            # JellyfinApi (Retrofit), AuthHeaderInterceptor, DTOs serializables
│   ├── local/          # SessionStore (DataStore Preferences)
│   └── repository/     # JellyfinRepository (auth, home, libraries, item detail, search, playback)
├── ui/
│   ├── theme/          # Material 3 dark cinema theme
│   ├── navigation/     # NavHost + rutas (Login, Home, Libraries, LibraryItems, Detail, Search, Player)
│   ├── components/     # Posters, cards, estados de carga/error, top/bottom bar
│   ├── login/          # LoginScreen + LoginViewModel
│   ├── home/           # HomeScreen + HomeViewModel
│   ├── libraries/      # LibrariesScreen, LibraryItemsScreen + ViewModels
│   ├── detail/         # DetailScreen + DetailViewModel (Movie / Series / Season / Episode)
│   ├── search/         # SearchScreen + SearchViewModel
│   └── player/         # PlayerScreen + PlayerViewModel (Media3 + timeline reporting)
├── JellyfinApp.kt      # Container manual de dependencias (AppContainer)
└── MainActivity.kt     # Edge-to-edge + Compose host
```

### Decisiones clave (llamadas del asistente)
- **Inyección de dependencias manual (`AppContainer`)** en lugar de Hilt/KSP: reduce configuración y tiempo de compilación en un proyecto de un solo módulo.
- **Autenticación con header `Authorization: MediaBrowser ...`**: formato estándar de Jellyfin incluyendo `Client`, `Device`, `DeviceId`, `Version` y `Token` cuando existe sesión.
- **Normalización de URL del servidor**: acepta `http://host:8096`, `https://dominio`, o `host:8096` (añadiendo `http://` si no trae esquema) y elimina barras finales duplicadas.
- **`usesCleartextTraffic="true"`** en el Manifest para permitir conexiones HTTP a servidores Jellyfin en red local.
- **URLs de imágenes**: construidas con `/Items/{id}/Images/Primary` y `/Backdrop` usando `maxWidth`/`quality` razonables para no sobrecargar memoria.
- **Playback fallback**: si ExoPlayer lanza un `PlaybackException` en modo *Direct Play*, intenta automáticamente una vez el stream HLS transcodificado; además el reproductor ofrece un selector rápido de modo (*Directo* / *Transcodificar*).
- **Pruebas unitarias**: cubrir la normalización de URLs, el formato del header `Authorization`, la deserialización de DTOs de Jellyfin y la lógica del `PlaybackReporter` / `JellyfinRepository` con `MockWebServer` o fakes.

## 6. Lo que queda abierto al constructor
- Versión exacta de Gradle Wrapper / AGP / Kotlin compatible con el JDK instalado en el equipo.
- Ajustes menores de espaciado, iconografía y paleta exacta dentro del tema oscuro Material 3.
