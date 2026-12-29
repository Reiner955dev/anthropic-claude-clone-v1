# Game Presencia

Aplicación Android para detectar el juego activo y publicar su actividad en Discord.

## Configuración de Discord
- Discord Application ID: `1526664152536580196`
- Rich Presence RPC sin autenticación está disponible en Android desde Social SDK 1.10+.
- En Android, Discord debe estar instalado y el usuario debe haber iniciado sesión en la aplicación oficial.
- La app debe integrar el paquete oficial `discord_partner_sdk.aar` y su biblioteca nativa siguiendo la guía Android del Social SDK.

## Estado actual
- Pantalla inicial Android y detección mediante Usage Access.
- Comprobación de si Discord está instalado y acceso directo para abrirlo.
- Application ID registrado en la documentación del proyecto.
- Integración nativa real pendiente de incorporar el SDK oficial y probar la comunicación RPC. No se debe mostrar como conectada antes de recibir confirmación de Discord.

## Pasos técnicos pendientes
1. Habilitar Discord Social SDK para esta aplicación desde Developer Portal y aceptar sus términos.
2. Descargar el SDK oficial y agregar el AAR y las bibliotecas nativas Android a la estructura Gradle/NDK.
3. Crear el puente JNI entre Kotlin y C++.
4. Inicializar `discordpp::Client`, configurar `SetApplicationId(1526664152536580196)`, preparar la actividad y llamar `UpdateRichPresence`.
5. Ejecutar `discordpp::RunCallbacks()` según el ciclo de vida requerido por el SDK.
6. Probar con Discord instalado y sesión iniciada en un dispositivo real.

No incluir client secrets ni contraseñas dentro del APK o del repositorio.

## Privacidad y límites
Android no expone automáticamente el mapa, modo, partida o estadísticas internas de cualquier juego. La detección genérica identifica la aplicación activa y su tiempo de sesión. No usa root, accesibilidad ni métodos ocultos.

## Compilación
Abrir la carpeta `game-presencia` en Android Studio y compilar el módulo `app`.

Última revisión de compilación: se alinearon los destinos JVM de Java y Kotlin en 17.
