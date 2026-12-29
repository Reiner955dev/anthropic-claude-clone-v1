# Game Presencia

Aplicación Android para detectar el juego activo y publicar su actividad en Discord.

## Estado del desarrollo
- Pantalla inicial Android y detección mediante Usage Access.
- Comprobación de si Discord está instalado y acceso directo para abrirlo.
- Integración real de Rich Presence todavía pendiente: no se muestra como conectada hasta que el SDK oficial esté integrado y probado.

## Discord Rich Presence en Android
Discord permite publicar Rich Presence por RPC sin un segundo login dentro de Game Presencia desde Social SDK 1.10+, siempre que Discord esté instalado y el usuario ya haya iniciado sesión en la app oficial. La app debe tener un Application ID válido y utilizar el SDK nativo oficial. No se debe pedir ni almacenar la contraseña de Discord.

Para terminar la integración se necesita:
1. El Application ID público de la aplicación creada en Discord Developer Portal.
2. El paquete oficial Discord Social SDK para Android/Standalone C++ y su configuración nativa.
3. Compilar y probar en un dispositivo Android con Discord instalado y una sesión iniciada.

No colocar client secrets ni contraseñas dentro del APK o del repositorio.

## Privacidad y límites
Android no expone automáticamente el mapa, modo, partida o estadísticas internas de cualquier juego. La detección genérica identifica la aplicación activa y su tiempo de sesión. No usa root, accesibilidad ni métodos ocultos.

## Compilación
Abrir la carpeta `game-presencia` en Android Studio y compilar el módulo `app`.
