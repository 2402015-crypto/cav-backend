# Base de datos CAV

## Script de inicialización

El archivo [`cav.sql`](../cav.sql) inicializa la base `cav` en MySQL 8 o posterior. Crea la base con `utf8mb4` y `utf8mb4_unicode_ci`, y define las tablas con motor InnoDB. Spring Boot no ejecuta este script al arrancar.

El script crea la base si no existe, selecciona `cav` y crea las tablas que falten. Al final carga datos iniciales mediante `INSERT ... ON DUPLICATE KEY UPDATE`. No contiene sentencias `DROP` ni `ALTER`, no crea usuarios MySQL ni concede permisos.

## Tablas

| Grupo | Tablas | Uso |
|---|---|---|
| Acceso y autorización | `roles`, `usuarios` | Cuentas, estado y rol. |
| Catálogos | `estatus_visita`, `tipos_visitante`, `marcas_vehiculo`, `colores_vehiculo`, `empresas`, `transportadoras` | Valores seleccionables para usuarios y registros. |
| Personas y vehículos | `conductores`, `vehiculos`, `datos_visitante` | Información asociada a vehículos y visitantes. |
| Operación | `registros_acceso` | Entradas, salidas, usuario y datos relacionados con cada acceso. |
| Auditoría | `auditoria` | Acciones registradas y su descripción. |
| Reconocimiento de placas | `ocr_historial`, `metricas_ocr` | Resultados, correcciones y métricas diarias del OCR. |
| Configuración | `configuracion` | Claves y valores iniciales; la aplicación Java actual no tiene una entidad ni un servicio que consulte esta tabla. |

Las claves foráneas conectan los registros de acceso con usuarios, vehículos, conductores, empresas, transportadoras, tipos de visitante y estados. `datos_visitante` se relaciona de forma única con un registro. La tabla de auditoría vincula sus eventos con el usuario y, cuando aplica, con un registro; el historial OCR puede vincularse con el registro y con el usuario que corrigió una placa.

El esquema incluye restricciones para estados de usuario, tipos de movimiento y métodos de registro, además de índices sobre claves foráneas y campos usados en búsquedas.

## Datos iniciales

El script inserta los roles `ADMIN` y `OPERATIVO`, estados de visita, tipos de visitante, valores `N/A` para marca y color, dos cuentas iniciales y valores iniciales de configuración. Las cuentas se crean con una contraseña temporal definida mediante su hash en el SQL; deben sustituirse o desactivarse antes de habilitar el sistema en producción.

Las operaciones de inserción se actualizan por clave duplicada. Una ejecución repetida puede restablecer descripciones de roles y catálogos, valores de configuración y algunos campos de las cuentas iniciales. La actualización de las cuentas no reemplaza sus contraseñas. No se debe ejecutar sobre una base existente sin revisar el efecto de esas operaciones y contar con un respaldo vigente.

`CREATE TABLE IF NOT EXISTS` no modifica tablas que ya existen: el script no actualiza la estructura de una instalación previa. Para cambios incrementales, revisar las [migraciones Flyway](../backend-cav/src/main/resources/db/migration/README.md); su ejecución automática está deshabilitada en la configuración actual.

## Inicialización de una base nueva

1. Conectarse a MySQL con una cuenta autorizada para crear bases, tablas y registros.
2. Revisar que el destino sea el servidor correcto y que la base `cav` no contenga datos que deban conservarse.
3. Abrir `cav.sql` en MySQL Workbench, HeidiSQL u otra herramienta compatible y ejecutar el script completo.
4. Crear por separado la cuenta de aplicación y sus permisos con la [plantilla `cav-app-user.sql.example`](https://github.com/2402015-crypto/cav-frontend/blob/main/deploy/windows/cav-app-user.sql.example).
5. Configurar `DB_URL`, `DB_USERNAME` y `DB_PASSWORD` para Spring Boot. Hibernate valida el esquema con `ddl-auto=validate`; no lo crea ni lo migra.

El script no es un respaldo. Para recuperar datos operativos, restaurar un dump de MySQL; ejecutar `cav.sql` no recupera registros eliminados ni sustituye un procedimiento de respaldo.

## Migraciones

Las migraciones versionadas están en `backend-cav/src/main/resources/db/migration/`. Su alcance y la diferencia entre las migraciones y el esquema completo de inicialización se describen en el [README de migraciones](../backend-cav/src/main/resources/db/migration/README.md).
