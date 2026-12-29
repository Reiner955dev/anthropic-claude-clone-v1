# Game Presencia

Aplicación Android para detectar qué juego está en primer plano y mostrar una presencia local de sesión.

## Alcance inicial
- Detectar aplicaciones en primer plano mediante Usage Access (permiso especial que el usuario concede manualmente).
- Permitir seleccionar qué aplicaciones se consideran juegos.
- Mostrar el juego detectado y la duración de la sesión.
- Incluir controles para pausar la detección y proteger la privacidad.
- Preparar una integración con Discord Rich Presence únicamente después de confirmar compatibilidad real del SDK con Android.

## Privacidad y límites
Android no expone automáticamente el mapa, modo, partida o estadísticas internas de cualquier juego. La primera versión solo puede identificar la aplicación activa y el tiempo de sesión. No usa root, accesibilidad ni métodos ocultos.

## Compilación
Abrir la carpeta `game-presencia` en Android Studio y compilar el módulo `app`.
