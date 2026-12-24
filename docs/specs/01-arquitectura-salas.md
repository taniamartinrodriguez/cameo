# Spec 01: Arquitectura Base, Dominio Común y Gestión de Salas

## Objetivo
Construir el esqueleto Maven multi-módulo de CAMEO (`cameo-common`, `cameo-server`, `cameo-client`) junto con el dominio base, las interfaces de los patrones de diseño obligatorios y la gestión de salas en el servidor (sin conectar todavía con TMDB real ni con la UI final en JavaFX).

## 1. Estructura Maven Multi-módulo
- `pom.xml` padre (Java 21, gestión de versiones de Jackson y JUnit 5).
- `cameo-common`:
    - `model`: `Movie`, `Actor`, `Player`, `Room`, `VoteType` (`YES`, `NO`, `MAYBE`), `GameModeType` (`MATCH`, `CINEPHILE`, `IMPOSTOR`).
    - `protocol`: mensajes serializables en JSON (`ClientMessage`, `ServerMessage`).
- `cameo-server`:
    - `mediator`: `GameRoomMediator` (interfaz) e implementación `DefaultGameRoomMediator`.
    - `factory`: `GameModeFactory` (interfaz Abstract Factory) + `RoundGenerator`, `ScoringRule`, `HintProvider`.
    - `decorator`: `MovieFilter` (interfaz Decorador) + filtros base (`BaseMovieFilter`, `GenreFilterDecorator`, `MinRatingFilterDecorator`, `MaxDurationFilterDecorator`).
    - `service`: `RoomManager` (crear salas por código de 4 caracteres, unir/salir jugadores).
- `cameo-client`:
    - Estructura inicial lista para JavaFX (`MainApp` mínimo que compile).

## 2. Requisitos de los Patrones
### Mediador (`GameRoomMediator`)
- Permite registrar jugadores en una sala (`joinRoom`), registrar votos (`submitVote`) y enviar mensajes de pista/chat (`broadcastClue`).
- **Regla de privacidad (Match):** Un voto individual no se envía a los demás jugadores; solo se emite un evento de `MATCH_FOUND` cuando todos los jugadores de la sala han votado `YES` a la misma película.
- **Regla de privacidad (Impostor):** Al repartir roles, cada jugador recibe únicamente su propio rol (`CREW` con la película completa o `IMPOSTOR` solo con una pista genérica). Nunca debe filtrarse la identidad del impostor en los mensajes enviados a los demás clientes.

### Abstract Factory (`GameModeFactory`)
- Define el contrato para crear `RoundGenerator`, `ScoringRule` y `HintProvider`.
- Para esta Spec 01, basta con definir las interfaces y una implementación stub/básica para cada modo que permita verificar la fábrica con tests.

### Decorador (`MovieFilter`)
- Permite encadenar filtros dinámicos sobre una lista de `Movie` sin modificar la clase base.
- Ejemplo de uso: `new MaxDurationFilterDecorator(new MinRatingFilterDecorator(new BaseMovieFilter(), 7.5), 120)`.

## 3. Criterios de Aceptación (Tests JUnit 5 obligatorios)
- [ ] `RoomManagerTest`: crear sala genera un código único de 4 caracteres; un jugador puede unirse y salir correctamente; error controlado si la sala no existe.
- [ ] `GameRoomMediatorTest`:
    - En modo `MATCH`, no se notifica `MATCH_FOUND` si solo vota uno o si alguien vota `NO`.
    - En modo `MATCH`, se notifica `MATCH_FOUND` exactamente cuando todos votan `YES` a la misma película.
    - En modo `IMPOSTOR`, solo un jugador recibe el rol `IMPOSTOR` y no recibe el título exacto de la película.
- [ ] `MovieFilterDecoratorTest`: encadenar `MinRatingFilterDecorator` y `MaxDurationFilterDecorator` filtra correctamente una lista de películas de prueba.
- [ ] `GameModeFactoryTest`: la fábrica devuelve implementaciones coherentes para cada `GameModeType`.
- [ ] `mvn test` pasa al 100% sin errores.