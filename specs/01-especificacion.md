# Cineverse — Especificación inicial (SDD)

Estado: propuesta v0.1.0; pendiente de validación.
Objetivo: ayudar a descubrir películas, seleccionar qué ver y aprender sobre cine mediante retos interactivos. Aplicación de escritorio con datos cinematográficos reales.

## Alcance
- RF01. Explorar un catálogo y filtrar por título.
- RF02. Ordenar películas por diferentes criterios y ver sus datos.
- RF03. Añadir y retirar películas de una lista personal.
- RF04. Consultar datos reales de TMDB con interfaz en español.
- RF05. Generar retos a partir de metadatos reales (años, géneros u otros atributos verificables), sin inventar preguntas.
- RF06. Historial de retos, puntuaciones y dificultad adaptable.
- RF07. Persistencia local de listas y progreso.
- RF08. Manejo de errores de conexión, ausencia de datos y estados de carga.
- RF09. Identificar fuentes y mostrar atribución exigida por TMDB antes del uso de datos o imágenes.

## Requisitos no funcionales
- Java 21, proyecto importable en VS Code, UI de escritorio.
- Interfaz en español; negro #0D0D0D, rojo #B91C2B, dorado #D4AF37, marfil #F5EFE6.
- Nunca guardar tokens en código, repositorio o logs; usar TMDB_TOKEN en fase 2.
- Red en segundo plano, sin bloquear la interfaz.
- Modelo independiente de Swing y la API.
- No reproducir vídeo ni distribuir contenido protegido; usar metadatos y recursos conforme a condiciones de la fuente.

## Criterios de aceptación
| ID | Dado / Cuando / Entonces | Estado |
|---|---|---|
| AC01 | Con un catálogo de prueba, al introducir un título, solo coinciden los elementos que lo contienen. | Fase 1 |
| AC02 | Al cambiar la estrategia de ordenación, se reorganizan los resultados sin modificar el catálogo. | Fase 1 |
| AC03 | Al marcar una película, aparece en Mi lista; al retirarla desaparece. | Fase 1 (memoria) |
| AC04 | Con token válido, se muestran metadatos reales, fuente y estado de carga. | Fase 2 |
| AC05 | Si falla la red o token, se muestra un error claro sin presentar datos ficticios como reales. | Fase 2 |
| AC06 | Al responder un reto, se actualiza la puntuación y se ofrece retroalimentación verificable. | Fase 3 |
| AC07 | Después de reiniciar, la lista y el historial se conservan. | Fase 4 |

## Fuera de alcance inicial
Streaming, reproducción de trailers, cuentas en la nube y red social.
