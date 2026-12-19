# GamePresence 0.5.0

Implementación Android independiente en la rama gamepresence-foundation. La rama principal del repositorio no se modifica.

## Mejoras de esta versión
- Panel Compose rediseñado para pantallas pequeñas, con desplazamiento vertical y protección de insets.
- Barras del sistema transparentes para evitar que la barra de navegación de Android tape el pie de la interfaz.
- El panel distingue entre detector activo, juego detectado y estado de espera.
- Cuando se detecta un juego nuevo, la app pregunta «¿Quieres mostrar este juego en Discord?» con botones Aceptar y Cancelar.
- La elección se guarda localmente. Cancelar descarta el juego actual sin volver a mostrar el diálogo continuamente mientras siga en primer plano.
- Se puede quitar manualmente el juego seleccionado.
- Nueva sección de configuración de Discord: comprueba si la app oficial está instalada, permite abrirla y guardar el ID público de la aplicación de Discord. El Application ID `1583915878624395316` queda precargado y guardado automáticamente como valor inicial.
- Se mantiene la detección local mediante UsageStatsManager y el servicio foreground.
- Se elimina el contador de juegos instalados para no confundirlo con juegos abiertos.
- Se añade selección manual de un nombre de juego, que prevalece sobre la detección automática.
- Se añade icono adaptativo propio de GamePresence.
- Se corrige el estado de primer plano al volver al launcher y se limpia el estado antiguo al iniciar el detector.

## Discord Rich Presence en Android
La documentación actual de Discord indica que Rich Presence directo está disponible en Android con Discord Social SDK 1.10 o posterior, sin OAuth de cuenta para el flujo directo. Requiere:
- La app de Discord instalada y con sesión iniciada.
- Una aplicación registrada en Discord Developer Portal y su ID público (`1583915878624395316` para esta instalación de GamePresence).
- El AAR oficial discord_partner_sdk.aar y el puente nativo Android/C++ integrado en el proyecto.

Esta revisión prepara la interfaz, el cargador JNI y el puente nativo opcional; guarda el ID de aplicación localmente, pero TODAVÍA NO publica actividad mientras falte el AAR oficial. El binario AAR no está incluido en este repositorio; se descarga después de habilitar Discord Social SDK para una aplicación en el Developer Portal. El código JNI/CMake está preparado; la compilación nativa y las pruebas de publicación quedan pendientes hasta incorporar el AAR oficial. No se solicitan contraseñas, tokens de usuario ni credenciales privadas.

## Privacidad
La detección y las preferencias se procesan localmente. Esta versión no transmite historial de uso ni nombres de aplicaciones a un servidor.

## Compilar y descargar
Abre la pestaña Actions del repositorio, selecciona GamePresence Android y espera a que el trabajo termine en verde. El APK aparece en Artifacts como gamepresence-debug-apk. Solo una ejecución completada correctamente confirma que el APK se generó.

## Pruebas pendientes
1. Probar el detector con varios juegos en un Android real.
2. Verificar el diálogo Aceptar/Cancelar con juegos clasificados por Android como CATEGORY_GAME.
3. Incorporar el AAR oficial de Discord Social SDK y compilar el puente JNI/CMake opcional.
4. Probar publicación y limpieza de presencia en una cuenta de prueba.
5. Revisar compatibilidad, consumo y políticas de distribución.


## Estado de compilación
La compilación automática en cada push está pausada mientras se completa la integración. El workflow queda disponible mediante ejecución manual desde GitHub Actions. No se debe considerar lista una APK nueva hasta validar una ejecución manual completa.
