# Arquitectura y patrones de diseño

## MVC
- Modelo: Movie, CatalogModel y SortStrategy. Mantienen catálogo y lista.
- Vista: MainView. Dibuja la interfaz Swing; delega eventos al controlador.
- Controlador: CatalogController. Traduce acciones de la vista a operaciones del modelo.
- La vista se suscribe a cambios del modelo mediante PropertyChangeSupport.

## Patrones implementados en fase 1
1. Estrategia: SortStrategy y sus alternativas permiten intercambiar el criterio de ordenación sin modificar el controlador.
2. Observador: CatalogModel notifica cambios; MainView responde reconstruyendo los resultados.

## Patrón previsto en fase 2
Adaptador: TmdbMovieRepository convertirá el JSON externo a Movie, aislando el dominio de los detalles de la API. Una interfaz MovieRepository admitirá proveedores de datos intercambiables.

## Diagrama lógico
```mermaid
classDiagram
  MainView --> CatalogController : acciones
  CatalogController --> CatalogModel : modifica
  MainView --> CatalogModel : consulta y suscripción
  CatalogModel --> SortStrategy : delega ordenación
  CatalogModel --> Movie : contiene
  SortStrategy <|.. SortOption
```

## Decisiones iniciales
- Swing permite ejecutar el prototipo con JDK 21, sin Maven ni JavaFX; en una fase posterior se valorará cambiar la tecnología visual si el usuario lo prefiere.
- Movie es inmutable; los identificadores se usan para la lista.
- Fase 1 usa elementos ficticios claramente identificados como datos de prueba. No cumple todavía RF04 ni RF05.
- API propuesta: TMDB v3, /discover/movie, lenguaje es-ES y token Bearer. Documentación: https://developer.themoviedb.org/reference/discover-movie ; https://developer.themoviedb.org/docs/authentication-application ; https://developer.themoviedb.org/docs/faq
