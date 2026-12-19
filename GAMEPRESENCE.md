# GamePresence — implementación independiente

Este directorio lógico vive en la rama `gamepresence-foundation` y el proyecto Android se encuentra en la raíz de esta rama para que Gradle y GitHub Actions puedan compilarlo directamente.

## Estado inicial
- App Android nativa con Kotlin y Jetpack Compose.
- Detección del paquete en primer plano mediante UsageStatsManager.
- El permiso de acceso de uso se concede manualmente desde Ajustes de Android.
- Servicio foreground con notificación persistente y control Activar/Desactivar.
- Workflow de GitHub Actions para generar un APK debug.

## Discord: límite técnico
La detección local no actualiza por sí sola el perfil personal de Discord. Discord no proporciona una API pública móvil general para que una app Android de terceros cambie la Rich Presence personal. La integración real necesita un companion de escritorio compatible con Discord RPC y una aplicación Discord de escritorio. No se utilizan tokens de usuario, self-bots ni endpoints privados.

## Compilar
En GitHub Actions, ejecuta el workflow **GamePresence Android** de esta rama. El APK de depuración aparecerá como artefacto cuando la compilación termine correctamente.

## Próximas tareas
1. Probar compilación y corregir errores del primer build.
2. Conectar el estado detectado entre servicio e interfaz mediante almacenamiento observable.
3. Añadir lista editable de juegos y exclusiones.
4. Añadir companion de escritorio y protocolo local autenticado.
5. Añadir pruebas instrumentadas y documentación de compatibilidad.
