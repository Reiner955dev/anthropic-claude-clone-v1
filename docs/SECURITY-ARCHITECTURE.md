# Orbit Shield — arquitectura de seguridad

## Flujo previsto para cada APK

1. El panel de desarrollador autentica al publicador y valida tamaño, extensión y límites de carga.
2. El archivo se almacena en un área privada de cuarentena; no se publica ni se sirve como descarga.
3. Se calcula SHA-256 y se registra el tamaño exacto del archivo.
4. Un trabajador aislado inspecciona estructura, manifiesto, permisos, componentes y certificados.
5. Se ejecutan motores de detección (por ejemplo ClamAV y reglas YARA) sobre una copia en un entorno restringido.
6. Los resultados se agregan a un informe con fecha, versión de reglas y limitaciones.
7. Revisión adicional antes de aprobar; los casos sospechosos quedan en cuarentena.
8. Solo los archivos aprobados se promocionan al almacenamiento público con metadatos y hash publicados.

## Límites y garantías

- Ningún antivirus detecta todas las amenazas. Un resultado limpio no es una garantía de seguridad.
- No ejecutar APKs no confiables en el servidor anfitrión ni en dispositivos de usuarios para analizarlos.
- El análisis dinámico, si se incorpora, debe ejecutarse en máquinas virtuales/sandboxes efímeros sin secretos y con red bloqueada por defecto.
- Conservar trazabilidad de quién publicó, revisó, aprobó o retiró cada versión.
- Mostrar permisos, certificado, versión, tamaño, SHA-256, fecha del análisis y advertencias al usuario.
- Un cambio de bytes genera un nuevo hash y requiere un nuevo análisis.

## Android

Orbit Store puede descargar y verificar paquetes. En Android normal debe abrir el instalador oficial del sistema y dejar que la persona confirme la instalación. No se debe intentar eludir esa autorización.


## Alcance implementado en esta rama

El worker actual comprueba que el archivo tenga estructura ZIP, que incluya `AndroidManifest.xml`, calcula SHA-256 y consulta ClamAV. No interpreta todavía todos los permisos/componentes del manifiesto, no valida criptográficamente certificados APK ni ejecuta análisis dinámico. Esas capacidades están planificadas y no deben anunciarse como activas. El resultado limpio solo permite pasar a revisión humana.
