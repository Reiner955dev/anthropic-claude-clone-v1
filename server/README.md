# Orbit Cloud API

API Express para Orbit Store.

## Endpoints

- \`GET /api/health\` — salud de API y PostgreSQL.
- \`GET /api/auth/csrf\` — obtiene token CSRF para la sesión.
- \`POST /api/auth/register\` — crea cuenta OrbitGo.
- \`POST /api/auth/login\` — inicia sesión.
- \`GET /api/auth/me\` — consulta la sesión.
- \`POST /api/auth/logout\` — cierra sesión.
- \`GET /api/apps\` — catálogo publicado.
- \`GET /api/apps/:versionId/download\` — URL S3 temporal para versión aprobada.
- \`POST /api/admin/apps/upload\` — carga APK en cuarentena (publisher/admin).
- \`GET /api/admin/uploads\` — cola de envíos (publisher ve los propios; admin ve todos).
- \`PATCH /api/admin/uploads/:id/review\` — aprobación o rechazo (solo admin).

Las rutas que modifican datos requieren \`X-CSRF-Token\`. Las sesiones usan cookies HttpOnly y PostgreSQL. Las contraseñas se guardan con bcrypt y no se pueden recuperar en texto legible.

## Roles

El registro público siempre crea rol \`user\`. Para promover una cuenta existente a admin en un entorno controlado:

\`\`\`bash
ORBIT_ADMIN_EMAIL=owner@example.com node scripts/promote-admin.js
\`\`\`

No expongas este script como endpoint público.

## Variables

Consulta \`.env.example\`. Producción requiere PostgreSQL, \`SESSION_SECRET\` fuerte, un bucket S3 privado y credenciales restringidas. Configura CORS y el dominio de cookie para que la web y API se sirvan bajo el mismo sitio. No publiques APK de cuarentena.
