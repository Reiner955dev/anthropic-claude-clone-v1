# Discord Social SDK: integración Android

## Ruta elegida
GamePresence usará el flujo oficial de Rich Presence directo para Android del Discord Social SDK 1.10 o posterior. La documentación de Discord indica que este flujo puede publicar presencia sin vincular OAuth si la app de Discord está instalada y tiene una sesión iniciada.

No se utilizarán self-bots, tokens de usuario, scraping ni endpoints privados.

## Requisitos antes de completar el puente nativo
1. Crear una aplicación en https://discord.com/developers/applications.
2. Habilitar Discord Social SDK para esa aplicación desde Developer Portal.
3. Descargar el SDK para Android desde la sección Downloads.
4. Colocar el archivo oficial discord_partner_sdk.aar en app/libs/.
5. Integrar la dependencia AAR con Prefab/CMake, llamar a DiscordSocialSdkInit.setEngineActivity(this) desde la Activity y ejecutar discordpp::RunCallbacks() de forma continua.
6. Crear el puente JNI que inicialice el Client con el ID público y publique/limpie la actividad con UpdateRichPresence.

## Estado de la rama
- UI de configuración: incorporada.
- Detección local de la aplicación Discord: incorporada.
- Apertura de Discord y acceso al Developer Portal: incorporados.
- Validación/guardado local del ID público: incorporados.
- Diálogo Aceptar/Cancelar para seleccionar un juego: incorporado.
- JNI/CMake, SetApplicationId y UpdateRichPresence: preparados en el repositorio.
- AAR oficial: pendiente de descargar desde el Developer Portal y colocar en app/libs/ para activar el código nativo. La app no debe mostrar “Conectado” ni afirmar que publicó presencia mientras no se haya añadido el AAR y verificado una actualización real.

## Seguridad
El ID de aplicación es público y no es una contraseña. No guardar secretos OAuth ni tokens personales en el APK. Si en el futuro se implementa vinculación de cuenta para funciones adicionales, debe utilizarse el flujo oficial PKCE del Social SDK y el esquema móvil discord-APP_ID:/authorize/callback.


## Nota de compilación nativa
El archivo `discord_presence.cpp` es la única unidad de traducción que define `DISCORDPP_IMPLEMENTATION` antes de incluir `discordpp.h`, como requiere el SDK. No definas esa macro en otros archivos.
