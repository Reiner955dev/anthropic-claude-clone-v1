# OrbitGo — cuentas y datos

- Contraseñas: almacenar únicamente hashes Argon2id (o bcrypt con parámetros actuales), nunca texto plano ni cifrado reversible.
- Transporte: HTTPS/TLS obligatorio.
- Sesiones: cookies Secure, HttpOnly y SameSite; rotación y revocación de sesiones.
- Protección: rate limiting, bloqueo progresivo, validación de entradas y protección CSRF cuando corresponda.
- Recuperación: tokens aleatorios de un solo uso, con vencimiento y almacenamiento mediante hash.
- Datos sincronizados: perfil mínimo, biblioteca, favoritos y preferencias. No recopilar más de lo necesario.
- Secretos de producción: variables de entorno o gestor de secretos, nunca dentro del repositorio.
- Administradores: MFA recomendado y registro de auditoría para publicaciones y moderación.

La pantalla de OrbitGo en el frontend es solo informativa. No implementa registro ni inicio de sesión real hasta conectar un backend seguro.
