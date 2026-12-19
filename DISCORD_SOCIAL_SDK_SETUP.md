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
- AAR oficial, JNI, SetApplicationId y UpdateRichPresence: pendientes de añadir después de disponer del AAR legítimo. La app no debe mostrar “Conectado” ni afirmar que publicó presencia antes de que el SDK confirme éxito.

## Seguridad
El ID de aplicación es público y no es una contraseña. No guardar secretos OAuth ni tokens personales en el APK. Si en el futuro se implementa vinculación de cuenta para funciones adicionales, debe utilizarse el flujo oficial PKCE del Social SDK y el esquema móvil discord-APP_ID:/authorize/callback.
