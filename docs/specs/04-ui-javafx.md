# Spec 04: Cliente de Escritorio JavaFX y Conexión HTTP

## Objetivo
Construir la interfaz gráfica de **CAMEO** en `cameo-client` usando **JavaFX 21**, conectada exclusivamente al servidor HTTP (`CameoHttpServer`) de la Spec 03. La UI debe ser limpia, moderna (tema oscuro tipo plataforma de cine) y respetar la regla estricta de arquitectura: **prohibido meter lógica de negocio o llamadas directas a TMDB en `cameo-client`**.

## 1. Cliente de Red (`com.cameo.client.net`)
- `CameoApiClient`:
    - Envuelve `java.net.http.HttpClient` y Jackson `ObjectMapper`.
    - Genera un `playerId` único y secreto (`UUID.randomUUID().toString()`) por sesión de cliente.
    - Métodos correspondientes a todos los endpoints del servidor:
        - `createRoom(GameModeType mode)`
        - `joinRoom(String code, String nickname)`
        - `leaveRoom(String code)`
        - `startRound(String code, StartRoundRequest filters)`
        - `submitVote(String code, long movieId, VoteType voteType)`
        - `pollMessages(String code)` (consulta `GET /api/rooms/{code}/messages?playerId=...`)
        - `getPopularMovies(int page)`
        - `searchMovies(String query)`
    - Excepción propia `ApiClientException` ante errores HTTP (400, 404, 502) o servidor inaccesible.
- **Polling en segundo plano:** `RoomPoller` (usando `ScheduledExecutorService`) que consulta `pollMessages` cada 1.5 segundos mientras el usuario esté en una sala y entrega los eventos en el hilo de JavaFX (`Platform.runLater`).

## 2. Vistas JavaFX (`com.cameo.client.ui`)
Navegación sencilla por escenas/paneles dentro de un único `Stage` (`1000x680` mínimo):
1. **Pantalla de Inicio / Lobby (`LobbyView`):**
    - Campo para la URL del servidor (por defecto `http://127.0.0.1:8080`).
    - Campo para el `nickname` del jugador.
    - Botones para **Crear sala** (selector de modo: `MATCH`, `CINEPHILE`, `IMPOSTOR`) o **Unirse a sala** (campo para código de 4 caracteres).
    - Feedback claro de errores (ej. servidor apagado o sala no encontrada).
2. **Sala de Espera y Juego (`RoomView`):**
    - Cabecera fija con el **código de sala** (grande, para dictarlo), el modo actual, la lista de `nicknames` conectados y botón **Salir**.
    - Botón **Iniciar Ronda** (con filtros opcionales visibles en modo `MATCH`: género y nota mínima).
    - **Panel dinámico según el modo:**
        - **MATCH:** Tarjeta de la película actual (título, año, géneros, nota, sinopsis) con botones grandes **NO**, **QUIZÁ** y **SÍ**. Al recibir `MATCH_FOUND`, muestra un aviso destacado con la película ganadora.
        - **CINEPHILE:** Muestra la pista de nivel 1 recibida al iniciar la ronda.
        - **IMPOSTOR:** Muestra claramente el rol asignado (`CREW` con la película completa o `IMPOSTOR` solo con la pista genérica) y una zona de mensajes/pistas de la sala.

## 3. Estilo Visual (`cameo-client/src/main/resources/styles.css`)
- Tema oscuro cinematográfico (fondos `#121218` / `#1E1E2A`, acento `#E50914` o `#F5C518`, texto claro `#F2F2F7`, botones redondeados y tarjetas con buen espaciado).

## 4. Criterios de Aceptación (Tests JUnit 5 obligatorios)
- [ ] `CameoApiClientTest`:
    - Probado contra un `HttpServer` local de prueba (puerto 0) o `StubHttpClient` sin depender de UI ni de internet.
    - Verifica `createRoom`, `joinRoom`, `submitVote`, `pollMessages` y el mapeo de errores 404/400 a `ApiClientException`.
    - Verifica que el cliente genera un `playerId` no vacío y lo envía en las peticiones sin exponerlo en modelos de vista.
- [ ] `mvn test` pasa al 100% en verde en los 3 módulos.
- [ ] `mvn -pl cameo-client javafx:run` compila y abre la ventana principal de CAMEO sin excepciones.