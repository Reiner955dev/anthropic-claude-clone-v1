# Orbit Store

Tienda Android en desarrollo: catálogo, fichas de aplicaciones, panel de publicación, Orbit Shield y cuentas OrbitGo.

## Estado actual

Esta rama contiene la primera base de interfaz web responsive y PWA:
- Navegación por Inicio, Aplicaciones, Juegos, Actualizaciones y Biblioteca.
- Búsqueda y fichas con datos explícitamente marcados como demostración.
- Tema claro/oscuro y menú móvil.
- Secciones iniciales de publicación y seguridad.
- Service worker para recursos estáticos.

## Importante

El catálogo actual contiene datos de muestra. No ofrece APK reales, registro de usuarios, carga de archivos al servidor, análisis antivirus ni instalaciones. Esas funciones requieren los servicios backend descritos en `docs/`. No se deben presentar como implementadas hasta probarlas.

## Desarrollo local

Sirve esta carpeta con un servidor HTTP estático. Por ejemplo:

```bash
python -m http.server 8080
```

Abre `http://localhost:8080`.

## Módulos siguientes

1. Orbit Cloud: API, base de datos y almacenamiento privado/público.
2. OrbitGo: autenticación segura, sesiones y sincronización.
3. Orbit Admin: carga autenticada, moderación y versiones.
4. Orbit Shield: cuarentena, hash, inspección APK y escaneo aislado.
5. Android: descarga verificada y entrega al instalador oficial.

Consulta `docs/SECURITY-ARCHITECTURE.md` y `docs/ORBITGO-SECURITY.md`.

## Rama

La implementación inicial se desarrolla en `orbit-store`. La rama `main` se conserva sin sobrescribir el proyecto anterior.
