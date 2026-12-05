# Migraciones de base de datos

Este directorio contiene las migraciones versionadas de Flyway:

- `V1__auth_users_baseline.sql`: define el esquema inicial de autenticación de Flyway.
- `V2__sprint_3_auth_users.sql`: añade estado de usuario, índices, roles y una cuenta semilla de pruebas.

La configuración base deja Flyway deshabilitado (`FLYWAY_ENABLED=false` por defecto); el perfil de producción lo deshabilita explícitamente. Producción valida el esquema existente con Hibernate y no aplica estos scripts durante el arranque.

El esquema operativo de instalación se encuentra en `cav.sql` en la raíz del repositorio. El contenido de las migraciones Flyway y el script de inicialización no deben considerarse intercambiables sin comprobar la compatibilidad de esquema y datos.

La migración V2 contiene un usuario semilla destinado a pruebas. No mantener esa cuenta activa en producción. Cualquier activación futura de Flyway requiere validar las migraciones y su estado de baseline en una base aislada antes de modificar el perfil de ejecución.
