# Orbit Store — seis fases

| Fase | Área | Entregables | Estado |
|---|---|---|---|
| 1 | Tienda web | Catálogo, búsqueda, navegación, diseño responsive, PWA | Base creada |
| 2 | Orbit Cloud | API Express, PostgreSQL, almacenamiento S3-compatible, Compose | Scaffold creado; requiere configuración y pruebas de despliegue |
| 3 | OrbitGo | Registro/login, hash de contraseña, sesiones PostgreSQL, CSRF | Backend y cliente web inicial |
| 4 | Orbit Admin | Rol de publicador, carga APK limitada, cuarentena, revisión | Backend y formulario inicial |
| 5 | Orbit Shield | SHA-256, validación de contenedor ZIP, ClamAV, worker separado, revisión humana | Worker inicial; no certifica que un APK sea seguro |
| 6 | Orbit Android | Descarga HTTPS, verificación SHA-256, entrega al instalador Android, CI y pruebas | Cliente Android inicial; requiere build, pruebas en dispositivo y conexión directa con el catálogo |

## Antes de producción

- Configurar secretos reales y rotarlos; no subir archivos .env.
- Configurar bucket privado y política que impida lectura pública de cuarentena.
- Aplicar migraciones al PostgreSQL desplegado.
- Ejecutar pruebas de integración y análisis de seguridad independientes.
- Completar inspección de manifiesto, certificados y reglas adicionales.
- Publicar política de privacidad, términos y proceso de retirada.
- Configurar backups, monitoreo, cuotas y moderación.
- Firmar la app Android con una clave guardada fuera del repositorio.

Un resultado limpio de ClamAV no garantiza seguridad. La publicación pública exige aprobación humana y trazabilidad.
