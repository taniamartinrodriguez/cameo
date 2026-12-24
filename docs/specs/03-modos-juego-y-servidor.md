# Spec 03: Modos de Juego Completos y Servidor de Red (REST/JSON)

## Objetivo
Conectar las fábricas de modos de juego (`MatchModeFactory`, `CinephileModeFactory`, `ImpostorModeFactory`) con `MovieRepository` y los decoradores de pistas de la Spec 02, y exponer la lógica de salas mediante un servidor HTTP/JSON ligero en `cameo-server` (usando `com.sun.net.httpserver.HttpServer` nativo de Java 21 para no añadir dependencias pesadas).

## 1. Integración de Modos de Juego en `cameo-server`
- **CinephileModeFactory:**
    - Conectar `HintProvider` con los decoradores de la Spec 02 (`MaskTitleHintDecorator`, `MaskNumbersHintDecorator`, `TruncateHintDecorator`) ofreciendo 3 niveles de pista progresiva (Nivel 1: censurada y truncada; Nivel 2: censurada completa; Nivel 3: sinopsis completa).
    - `RoundGenerator` selecciona películas reales desde `MovieRepository` y puede generar el reto del **actor intruso** (3 actores reales del reparto + 1 actor falso de otra película).
    - `ScoringRule` otorga más puntos si se acierta con menos pistas usadas.
- **MatchModeFactory:**
    - `RoundGenerator` aplica la cadena de `MovieFilter` (género, nota mínima, duración máxima) sobre las películas obtenidas de `MovieRepository`.
- **ImpostorModeFactory:**
    - `HintProvider` genera una pista genérica segura (primer género + década, sin revelar nunca el título) para el jugador `IMPOSTOR`.

## 2. Servidor de Red en `com.cameo.server.api`
Implementar `CameoHttpServer` usando `com.sun.net.httpserver.HttpServer` y Jackson `ObjectMapper`:
- `POST /api/rooms` — Crea una sala con `{ "mode": "MATCH" | "CINEPHILE" | "IMPOSTOR" }` y devuelve el código de 4 caracteres.
- `POST /api/rooms/{code}/join` — Une un jugador (`Player`) a la sala.
- `POST /api/rooms/{code}/leave` — Saca un jugador de la sala.
- `POST /api/rooms/{code}/vote` — Registra un voto en modo `MATCH` (`playerId`, `movieId`, `voteType`) y devuelve si hubo `MATCH_FOUND`.
- `POST /api/rooms/{code}/start` — Inicia una ronda (en `IMPOSTOR`, reparte roles y devuelve solo el estado correspondiente).
- `GET /api/movies/popular?page=N` — Devuelve películas populares desde `MovieRepository` (cacheado).
- `GET /api/movies/search?q=...` — Busca películas por texto.
- Manejo de errores HTTP limpio: `400` (JSON inválido o parámetros erróneos), `404` (sala no encontrada), `502` (error de TMDB).
- Clase `ServerMain` que lee `TMDB_API_KEY` (si falta, avisa claramente o permite arrancar en modo demo con un repositorio de prueba en memoria si se pasa `--demo`), envuelve `TmdbClient` en `TmdbCache` y arranca `CameoHttpServer` en el puerto `8080`.

## 3. Criterios de Aceptación (Tests JUnit 5 obligatorios)
- [ ] `CinephileModeTest`:
    - Las pistas de nivel 1, 2 y 3 son progresivamente más reveladoras y nivel 1 oculta título y números.
    - La puntuación es mayor al acertar con menos pistas.
    - El reto del actor intruso contiene exactamente 3 actores reales y 1 intruso (no presente en el reparto real).
- [ ] `ImpostorModeTest`:
    - La pista genérica nunca contiene el título de la película.
- [ ] `CameoHttpServerTest`:
    - Levanta el servidor en un puerto aleatorio (`0`) usando un `MovieRepository` stub (sin internet).
    - Verifica el flujo completo vía `HttpClient`: crear sala → unir 2 jugadores → votar ambos `YES` → recibir `MATCH_FOUND`.
    - Verifica que un código de sala inexistente devuelve `404`.
    - Verifica que `GET /api/movies/popular` devuelve JSON válido de `Movie`.
- [ ] `mvn test` pasa al 100% en verde.