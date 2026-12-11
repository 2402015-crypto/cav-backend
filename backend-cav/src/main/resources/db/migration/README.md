# Migraciones Flyway

Este directorio contiene dos migraciones versionadas para el esquema de autenticación:

| Archivo | Alcance |
|---|---|
| `V1__auth_users_baseline.sql` | Crea las tablas mínimas `roles` y `usuarios`. |
| `V2__sprint_3_auth_users.sql` | Añade el estado de usuario, normaliza los nombres de roles e incorpora índices y una cuenta de prueba. |

Estas migraciones no definen el esquema operativo completo de CAV. El script de inicialización [cav.sql](../../../../../../cav.sql) crea la base completa y sus datos iniciales; ambas rutas no deben combinarse en una instalación sin validar previamente el estado del esquema.

Flyway está deshabilitado por defecto en la configuración base y explícitamente en producción. Hibernate valida el esquema existente con `ddl-auto=validate`; no crea ni actualiza tablas durante el arranque productivo.

La migración V2 inserta una cuenta de prueba. No mantener esa cuenta activa en producción. Cualquier activación de Flyway requiere validar las migraciones, el baseline y los datos de destino en una base aislada.
