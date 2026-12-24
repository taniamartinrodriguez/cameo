# CLAUDE.md - CAMEO

## Descripción del Proyecto
**CAMEO** es una plataforma social y de juego en Java sobre cine y series, alimentada por datos reales de **TMDB API**. Combina tres modos sobre un mismo dominio:
1. **CineMatch (Utilidad):** Sala grupal donde los usuarios votan películas (Sí/No/Quizá) hasta encontrar un Match.
2. **Cinephile Challenge (Quiz):** Retos individuales/competitivos (sinopsis censurada, póster pixelado, actor intruso).
3. **Impostor de Cine (Social):** Todos ven la misma película menos un impostor que solo recibe una pista vaga.

## Stack Tecnológico
- **Lenguaje:** Java 21
- **Build:** Maven multi-módulo (`cameo-common`, `cameo-server`, `cameo-client`)
- **UI:** JavaFX (en `cameo-client`)
- **JSON:** Jackson (`jackson-databind`)
- **Tests:** JUnit 5 (obligatorio en lógica de negocio, patrones y servicios)
- **API Externa:** TMDB API (leer siempre desde la variable de entorno `TMDB_API_KEY`; prohibido hardcodear claves).

## Arquitectura Estricta: Cliente-Servidor
- `cameo-common`: Modelos de dominio compartidos, DTOs, enums y mensajes de protocolo (JSON). Sin lógica de red ni de UI.
- `cameo-server`: Gestión de salas, concurrencia, lógica de juego, integración con TMDB, caché en memoria y protección de la API Key.
- `cameo-client`: Interfaz gráfica JavaFX y cliente de red. **Prohibido** meter lógica de negocio o llamadas directas a TMDB aquí.

## Patrones de Diseño Obligatorios
1. **Mediador (`GameRoomMediator`):** Centraliza la comunicación dentro de cada sala. Garantiza que los votos de CineMatch no se revelen hasta el Match y que el rol del Impostor nunca se filtre a otros clientes.
2. **Abstract Factory (`GameModeFactory`):** Crea las familias de objetos (`RoundGenerator`, `ScoringRule`, `HintProvider`) para cada modo de juego.
3. **Decorador:**
    - Filtros dinámicos de búsqueda en CineMatch (`MovieFilter`).
    - Pistas progresivas en Cinephile Challenge (censura de texto / pixelado de póster).

## Flujo de Trabajo SDD (Spec-Driven Development)
1. **Nunca escribas código** sin haber leído la especificación correspondiente en `docs/specs/`.
2. Propón siempre primero el plan de archivos, interfaces y tests unitarios antes de implementar.
3. Implementa de forma limpia y modular siguiendo la arquitectura Cliente-Servidor.
4. Ejecuta `mvn test` tras cada cambio y autocorrige cualquier fallo hasta que todos los tests pasen.