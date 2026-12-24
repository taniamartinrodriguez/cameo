# Spec 02: Integración con TMDB API, Caché y Decoradores de Pistas

## Objetivo
Conectar `cameo-server` con datos reales de **TMDB API** (`https://api.themoviedb.org/3`) mediante `java.net.http.HttpClient`, añadir un caché en memoria para reducir llamadas repetidas y completar los decoradores de pistas progresivas para el modo `CINEPHILE`.

## 1. Configuración y Seguridad
- La API Key de TMDB se leerá exclusivamente de la variable de entorno `TMDB_API_KEY`.
- **Prohibido** hardcodear la clave en el código o en archivos de propiedades versionados.
- Si `TMDB_API_KEY` no está definida al instanciar el cliente real, lanzar `IllegalStateException` con un mensaje claro.
- Todas las llamadas usarán `language=es-ES` por defecto.

## 2. Nuevo Paquete `com.cameo.server.tmdb`
- `MovieRepository` (interfaz):
    - `List<Movie> fetchPopularMovies(int page)`
    - `Optional<Movie> fetchMovieById(long id)`
    - `List<Actor> fetchMovieCast(long movieId)`
    - `List<Movie> searchMovies(String query)`
- `TmdbClient` (implementación de `MovieRepository`):
    - Usa `java.net.http.HttpClient` y Jackson `ObjectMapper`.
    - Mapea correctamente los campos de TMDB (`id`, `title`, `vote_average`, `runtime`, `overview`, `genres` / `genre_ids`).
    - Construye una excepción propia `TmdbApiException` ante errores HTTP (4xx/5xx), timeouts o fallos de parseo JSON.
- `TmdbCache` (caché en memoria con `ConcurrentHashMap`):
    - Envuelve a un `MovieRepository` (patrón Decorador/Proxy).
    - Cachea películas por ID, listas de populares por página y reparto por `movieId`.
    - Permite TTL configurable (por defecto 30 minutos) para no servir datos obsoletos eternamente.
    - Incluye un método `clear()` para tests.

## 3. Decoradores de Pistas en `com.cameo.server.decorator`
Para el modo `CINEPHILE` (sinopsis censurada progresivamente):
- `HintText` (interfaz): `String render(Movie movie)`.
- `BaseOverviewHint`: devuelve la sinopsis (`overview`) tal cual.
- `HintTextDecorator` (abstracta): envuelve un `HintText`.
- `MaskTitleHintDecorator`: reemplaza cualquier aparición del título de la película (sin distinguir mayúsculas/minúsculas) por `"[***]"`.
- `MaskNumbersHintDecorator`: oculta años o números en la sinopsis reemplazándolos por `"[####]"`.
- `TruncateHintDecorator`: limita la sinopsis a los primeros N caracteres terminando en `"..."`.

## 4. Criterios de Aceptación (Tests JUnit 5 obligatorios)
Todos los tests deben ejecutarse **sin conexión real a internet** (inyectando un `HttpClient` falso/stub o un `MovieRepository` stub):
- [ ] `TmdbClientTest`:
    - Parsea correctamente un JSON real simulado de `/movie/popular` y `/movie/{id}` en objetos `Movie`.
    - Parsea correctamente `/movie/{id}/credits` en lista de `Actor`.
    - Lanza `TmdbApiException` si la respuesta HTTP es 401 o 500.
    - Lanza `IllegalStateException` si `TMDB_API_KEY` está vacía o nula.
- [ ] `TmdbCacheTest`:
    - Dos llamadas seguidas a `fetchMovieById(id)` solo invocan al repositorio subyacente **1 vez**.
    - `clear()` invalida el caché y provoca una nueva llamada al repositorio.
    - Respeta la expiración por TTL (usando un `Clock` inyectable para testear sin `Thread.sleep`).
- [ ] `HintTextDecoratorTest`:
    - `MaskTitleHintDecorator` oculta el título aunque esté en minúsculas o mayúsculas.
    - `MaskNumbersHintDecorator` oculta años como `1999` o `2024`.
    - Encadenar `TruncateHintDecorator(MaskNumbersHintDecorator(MaskTitleHintDecorator(new BaseOverviewHint())))` funciona correctamente.
- [ ] `mvn test` pasa al 100% en verde.