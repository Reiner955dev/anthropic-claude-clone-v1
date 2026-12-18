# Orbit Store Android

Cliente Android inicial en Kotlin.

## Compilar debug

Requisitos: JDK 17, Android SDK 35 y Gradle 8.9.

\`\`\`bash
gradle -p android assembleDebug
\`\`\`

El APK de prueba se genera en \`android/app/build/outputs/apk/debug/app-debug.apk\`.

## Flujo de descarga segura

1. Recibe una URL HTTPS y el SHA-256 publicado por Orbit Cloud.
2. Descarga con Android DownloadManager.
3. Calcula SHA-256 localmente.
4. Si no coincide, elimina el archivo y bloquea el flujo de instalación.
5. Si coincide, permite abrir el instalador oficial de Android.
6. Android solicita la autorización correspondiente y la persona confirma la instalación.

Este prototipo consulta `GET /api/apps/:versionId/download` en Orbit Cloud. Copia el ID de versión desde la ficha publicada y configura la URL HTTPS de la API. La integración de inicio de sesión OrbitGo y enlaces profundos desde la web queda pendiente. No instala aplicaciones silenciosamente ni evita los controles de Android.

## Lanzamiento

El artefacto CI es una compilación debug para pruebas, no una versión de distribución. Una versión release necesita una clave de firma custodiada fuera del repositorio y un proceso de actualización probado.
