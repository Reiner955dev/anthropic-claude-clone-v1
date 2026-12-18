# Desarrollo local

1. Copia \`server/.env.example\` a \`server/.env\` y cambia los secretos locales.
2. Inicia servicios con \`docker compose up --build\`.
3. Crea el bucket privado \`orbit-quarantine\` en MinIO (consola puerto 9001).
4. Copia `config.example.js` a `config.js` y abre la web con un servidor estático en el puerto 8080.
5. La API escucha en el puerto 4000. Antes de cargar los scripts del frontend define \`window.ORBIT_API_BASE = "http://localhost:4000/api"\`.
6. Registra una cuenta OrbitGo y promuévela para pruebas: \`ORBIT_ADMIN_EMAIL=correo@example.com node server/scripts/promote-admin.js\`.
7. Ejecuta \`cd server && npm install && npm test\`.

No reutilices contraseñas de ejemplo ni publiques el archivo .env. Los servicios locales son solo para desarrollo.
