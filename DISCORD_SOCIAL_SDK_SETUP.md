# Discord Social SDK: integración Android

## Ruta elegida
GamePresence utilizará Rich Presence directo mediante RPC del Discord Social SDK para Android 1.10 o posterior. La documentación oficial confirma que este flujo puede publicar presencia sin OAuth cuando la app oficial de Discord está instalada y la cuenta tiene sesión iniciada.

Referencias oficiales:
- Rich Presence directo y requisitos Android: https://docs.discord.com/developers/discord-social-sdk/development-guides/setting-rich-presence
- Configuración Android, AAR, Prefab, CMake y Activity: https://docs.discord.com/developers/discord-social-sdk/development-guides/account-linking-on-mobile
- Descargas y configuración del SDK: https://discord.com/developers/applications

No se utilizarán self-bots, tokens de usuario, scraping ni endpoints privados.

## Requisitos antes de completar el puente nativo
1. Crear o seleccionar una aplicación propia en Discord Developer Portal.
2. Habilitar Discord Social SDK para esa aplicación y descargar la distribución Android oficial.
3. Colocar el archivo oficial `discord_partner_sdk.aar` en `app/libs/`.
4. Integrar la dependencia AAR con Prefab/CMake.
5. Inicializar el SDK desde la Activity mediante `DiscordSocialSdkInit.setEngineActivity(this)` y ejecutar `discordpp::RunCallbacks()` continuamente.
6. Usar el ID público de la aplicación que pertenece al desarrollador. GamePresence no preconfigura un ID de terceros o de ejemplo.

## Estado de la rama
- UI de configuración: incorporada.
- Detección local de la aplicación Discord: incorporada.
- Apertura de Discord y acceso al Developer Portal: incorporados.
- Validación y guardado local del ID público: incorporados.
- Diálogo Aceptar/Cancelar para seleccionar un juego: incorporado.
- JNI/CMake, `SetApplicationId` y llamada a `UpdateRichPresence`: preparados, aún pendientes de compilar y verificar con el SDK oficial real.
- AAR oficial: pendiente de ser incorporado desde la distribución autorizada.
- Confirmación de publicación: pendiente de manejar y comprobar el resultado asíncrono del SDK en un dispositivo real.

La app no debe mostrar “Conectado” ni afirmar que publicó presencia mientras no se haya añadido el AAR, compilado el puente y verificado una actualización real.

## Seguridad y privacidad
El ID de aplicación es público y no es una contraseña. No guardar secretos OAuth ni tokens personales en el APK. No solicitar ni utilizar tokens de usuario. Si más adelante se implementa vinculación de cuenta para otras funciones, debe seguirse el flujo oficial de autorización móvil del SDK.

## Nota de compilación nativa
El archivo `discord_presence.cpp` es la única unidad de traducción que define `DISCORDPP_IMPLEMENTATION` antes de incluir `discordpp.h`, como requiere el SDK. No definas esa macro en otros archivos.
