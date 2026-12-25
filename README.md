# Cineverse · v0.1.0

Prototipo inicial de una aplicación de descubrimiento y retos de cine, desarrollado mediante SDD. Nombre provisional. Interfaz en español, con rojo, negro y dorado.

## Ejecutar en VS Code
1. Instala JDK 21 y la extensión Extension Pack for Java.
2. Descomprime el ZIP y abre la carpeta Cineverse.
3. Abre `src/main/java/cineverse/Main.java` y pulsa Run Java.

También puedes usar una terminal desde la carpeta Cineverse:
```bash
mkdir -p out
javac -encoding UTF-8 -d out $(find src/main/java src/test/java -name '*.java')
java -cp out cineverse.Main
java -cp out cineverse.CatalogTest
```

En PowerShell:
```powershell
New-Item -ItemType Directory -Force out
$files = Get-ChildItem src -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac -encoding UTF-8 -d out $files
java -cp out cineverse.Main
java -cp out cineverse.CatalogTest
```

## Estado
- Funcional: catálogo ficticio, búsqueda, tres criterios de ordenación, lista en memoria.
- MVC, Estrategia y Observador implementados.
- Pendiente: API real TMDB, imágenes, persistencia, recomendaciones y retos.
- Los registros de prueba son ficticios; no representan películas reales.

## SDD
Consulta specs/ para requisitos, arquitectura, criterios y plan. AGENTS.md establece el flujo del agente.
