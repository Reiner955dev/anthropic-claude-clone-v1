# GamePresence 0.2.0

Implementación Android independiente en la rama `gamepresence-foundation`. La rama principal del repositorio no se modifica.

## Funciones incluidas
- App Android nativa con Kotlin y Jetpack Compose.
- Detección local de la app en primer plano mediante `UsageStatsManager`.
- Conservación del último paquete activo entre consultas incrementales para evitar perder el estado después de dos minutos.
- Clasificación de juegos cuando la aplicación instalada declara la categoría Android `CATEGORY_GAME`.
- Conteo de juegos visibles en el launcher, sin solicitar el permiso amplio `QUERY_ALL_PACKAGES`.
- Permiso de acceso de uso concedido manualmente desde Ajustes.
- Servicio foreground con notificación persistente, estado actualizado y acción para detenerlo.
- Panel que muestra nombre, paquete y si Android reconoce la app como juego.
- GitHub Actions ejecuta pruebas unitarias disponibles y genera el APK debug como artefacto.

## Privacidad
La detección se realiza en el dispositivo. Esta versión no transmite el historial de uso ni los nombres de apps a un servidor. Android requiere que la persona conceda explícitamente el acceso de uso.

## Discord Rich Presence
La app Android todavía no publica Rich Presence directamente. La API pública de Discord no ofrece un método móvil general para cambiar la presencia personal de una cuenta. La solución prevista es un companion de escritorio que reciba la actividad del teléfono por una conexión local autenticada y la publique mediante Discord RPC oficial. No se usan tokens personales, self-bots ni endpoints privados.

## Compilar y descargar
Abre la pestaña Actions del repositorio, selecciona **GamePresence Android** y espera a que el trabajo termine en verde. El APK aparece en Artifacts como `gamepresence-debug-apk`. Solo una ejecución completada correctamente confirma que el APK se generó.

## Pendiente de verificación y siguientes fases
1. Confirmar el resultado de la compilación de la versión 0.2.0 en GitHub Actions.
2. Probar detección real en un dispositivo Android, incluyendo cambios rápidos entre apps y modo ahorro de batería.
3. Añadir lista editable de juegos y exclusiones.
4. Añadir companion de escritorio y protocolo local autenticado para Discord RPC.
5. Añadir pruebas instrumentadas y guía de instalación.
