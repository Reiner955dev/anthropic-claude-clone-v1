# Orbit Store

Orbit Store es una tienda Android en desarrollo con catálogo web, cuentas OrbitGo, publicación moderada de APK, análisis en cuarentena (Orbit Shield) y un cliente Android de descarga verificada.

## Estado comprobado

- **Web:** interfaz responsive/PWA con fichas de demostración y catálogo dinámico desde Orbit Cloud cuando se configura la API.
- **Orbit Cloud:** API Express, PostgreSQL, sesiones HttpOnly, bcrypt, CSRF, roles y enlaces temporales de descarga S3.
- **OrbitGo:** registro e inicio de sesión conectados al backend; la sincronización de biblioteca todavía no está implementada.
- **Orbit Admin:** envío de APK a almacenamiento privado y cola de revisión. Solo administradores pueden aprobar o rechazar.
- **Orbit Shield:** worker separado, comprobación del contenedor ZIP/manifiesto, SHA-256 y ClamAV. Un resultado limpio no garantiza que el APK sea seguro; se requiere revisión humana.
- **Android:** cliente Kotlin que solicita una versión publicada, descarga mediante DownloadManager y verifica SHA-256 antes de abrir el instalador oficial de Android.
- **CI:** el commit `3af87475e2f42738717d4973e15060bae6807fbb` pasó los trabajos backend/frontend y compilación Android. Se generó el artefacto `orbit-store-android-debug`. Los commits posteriores vuelven a ejecutar CI.

## Límites actuales

El backend y los clientes están implementados como primera versión, pero **no existe todavía un despliegue de producción verificado**. Faltan configurar un PostgreSQL gestionado, bucket S3 privado, secretos, dominio HTTPS, permisos CORS/cookies y monitoreo. También falta probar el flujo completo en un dispositivo Android real.

El escáner actual no realiza análisis dinámico, no interpreta exhaustivamente permisos/componentes y no valida certificados de firma APK. No se debe describir Orbit Shield como una garantía de seguridad.

## Desarrollo local

1. Copia `server/.env.example` a `server/.env` y genera un `SESSION_SECRET` aleatorio de al menos 32 caracteres.
2. Ejecuta `docker compose up --build` desde la raíz.
3. Copia `config.example.js` a `config.js` y configura `window.ORBIT_API_BASE = "http://localhost:4000/api"`.
4. Sirve la web desde el puerto 8080, por ejemplo con `python -m http.server 8080`.
5. Consulta `docs/LOCAL-DEVELOPMENT.md` y `server/README.md` para inicializar una cuenta administradora y probar la cola de moderación.

No subas `.env`, claves de firma Android ni credenciales al repositorio.

## Android APK

La compilación de CI publica un artefacto temporal en GitHub Actions llamado `orbit-store-android-debug`. Es una compilación de depuración, no una versión de distribución firmada para producción.

## Despliegue web

La vista previa de GitHub Pages se ejecuta manualmente desde Actions después de activar **Settings → Pages → Build and deployment → GitHub Actions**. GitHub Pages solo aloja el frontend estático; no despliega Orbit Cloud.

## Rama de trabajo

El desarrollo de Orbit Store se realiza en `orbit-store`. La rama `main` se conserva separada.
