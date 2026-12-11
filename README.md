# CAV Backend

## Alcance

Aplicación Spring Boot que expone la API de CAV, autentica y autoriza solicitudes, persiste información en MySQL y se comunica con el servicio OCR. En producción, el JAR también sirve los recursos estáticos compilados del frontend.

## Arquitectura

```mermaid
flowchart LR
    Browser["Navegador"]
    Spring["Spring Boot API"]
    Database[("MySQL")]
    OCR["FastAPI OCR"]
    Static["Frontend Vue en el JAR"]

    Browser -->|HTTPS / HTTP local| Spring
    Spring -->|JDBC| Database
    Spring -->|HTTP local| OCR
    Spring --> Static
```

Los controladores reciben solicitudes HTTP y delegan su procesamiento a servicios, repositorios Spring Data JPA y entidades. El backend usa sesiones sin estado y JWT Bearer para las rutas protegidas.

## Tecnologías

| Componente | Tecnología |
|---|---|
| Runtime | Java 21 |
| Framework | Spring Boot 4.1.1 |
| Build | Maven Wrapper 3.9.16 |
| Persistencia | Spring Data JPA, Hibernate y MySQL Connector/J |
| Autenticación | Spring Security y JJWT 0.12.7 |
| Documentación de API | Springdoc OpenAPI 3.0.0; deshabilitada en producción |
| Pruebas | JUnit/Spring Boot Test y H2 |
| OCR | Servicio FastAPI separado; ver [ocr-service/README.md](ocr-service/README.md) |

## API y autorización

Las rutas REST tienen el prefijo `/api`. Las reglas principales están definidas en `SecurityConfig`:

| Rutas | Acceso |
|---|---|
| `GET /api/status`, `POST /api/auth/login` | Públicas |
| `/api/entradas/**`, `/api/salidas/**` | Roles `ADMIN` y `OPERATIVO` |
| `/api/ocr/**` | `ADMIN` y `OPERATIVO`; `/api/ocr/metricas/**` requiere `ADMIN` |
| Lectura de `/api/catalogos/**`, `/api/empresas/**`, `/api/transportadoras/**` | `ADMIN` y `OPERATIVO` |
| Escritura de catálogos, empresas y transportadoras | `ADMIN` |
| `/api/usuarios/**`, `/api/bitacora/**`, `/api/admin/**` | `ADMIN` |

Las demás rutas de API requieren autenticación. El contrato de endpoints también está disponible en `backend-cav/postman/CAV-Sprint-3.postman_collection.json`.

El login valida la cuenta activa y la contraseña BCrypt y emite un JWT firmado. `JWT_SECRET` es configuración externa; en producción debe ser Base64 válido y decodificar al menos 32 bytes. La expiración predeterminada es de 480 minutos y se configura con `JWT_EXPIRATION_MINUTES`. El endpoint de logout no revoca tokens en el servidor.

## Configuración de ejecución

Las propiedades están en `backend-cav/src/main/resources/application*.properties`. Spring Boot no carga archivos `.env` por sí solo; las variables deben estar en el entorno del proceso o ser inyectadas por el servicio de despliegue.

| Perfil | Configuración |
|---|---|
| Base | Perfil predeterminado `prod`; MySQL, `ddl-auto=validate`, Flyway deshabilitado por defecto. |
| `dev` | HTTP en el puerto `8080`, CORS local y logging de desarrollo. |
| `prod` | HTTPS en el puerto `8443`, keystore PKCS12, MySQL externo al proceso, Flyway y OpenAPI deshabilitados. |
| `test` | H2 en memoria, `create-drop` y clave JWT exclusiva de pruebas. |

Variables principales:

| Variable | Propósito |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Conexión MySQL; producción usa la base `cav`. |
| `JWT_SECRET`, `JWT_EXPIRATION_MINUTES` | Firma y duración de tokens. |
| `SERVER_PORT`, `SERVER_ADDRESS` | Puerto y dirección de escucha. |
| `SERVER_SSL_ENABLED`, `SERVER_SSL_KEY_STORE`, `SERVER_SSL_KEY_STORE_PASSWORD`, `SERVER_SSL_KEY_STORE_TYPE`, `SERVER_SSL_KEY_ALIAS` | Configuración TLS del perfil productivo. |
| `CORS_ALLOWED_ORIGINS` | Orígenes autorizados cuando frontend y API no comparten origen. |
| `APP_TIME_ZONE` | Zona horaria de aplicación y JDBC; predeterminada `America/Cancun`. |
| `OCR_BASE_URL`, `OCR_CONNECT_TIMEOUT_MS`, `OCR_READ_TIMEOUT_MS` | Conexión y tiempos límite para el servicio OCR. |
| `LOG_FILE`, `LOG_LEVEL`, `APP_LOG_LEVEL`, `LOG_MAX_FILE_SIZE`, `LOG_MAX_HISTORY`, `LOG_TOTAL_SIZE_CAP` | Destino y rotación de logs productivos. |

`backend-cav/.env.example` contiene valores de desarrollo. La plantilla productiva se mantiene en `deploy/windows/.env.production.example` del repositorio frontend. No almacenar credenciales reales en el código, el JAR ni el bundle del frontend.

## Persistencia y migraciones

El esquema operativo se inicializa con [`cav.sql`](cav.sql). El archivo crea la base y sus tablas, e inserta datos de catálogo y cuentas iniciales. La guía de tablas, datos sembrados y condiciones de ejecución está en [docs/database.md](docs/database.md).

Las migraciones Flyway se ubican en `backend-cav/src/main/resources/db/migration/`. No son intercambiables con `cav.sql`; su alcance y estado están descritos en el [README de migraciones](backend-cav/src/main/resources/db/migration/README.md). Hibernate valida el esquema al arrancar y no lo crea. Flyway está deshabilitado en producción.

## Desarrollo y validación

Desde `backend-cav`, compilar, ejecutar pruebas y empaquetar:

```powershell
.\mvnw.cmd --batch-mode verify
```

Las pruebas usan H2 según `application-test.properties`; no requieren conexión a MySQL. Para iniciar el perfil de desarrollo, prepara las variables de entorno y ejecuta:

```powershell
.\mvnw.cmd -Dspring-boot.run.profiles=dev spring-boot:run
```

El servidor local escucha en `http://localhost:8080`. El build integrado que compila el frontend y lo incorpora al JAR está documentado en el [procedimiento de despliegue](https://github.com/2402015-crypto/cav-frontend/blob/main/docs/server-deployment.md).

## Documentación relacionada

- [Inicialización y estructura de la base de datos](docs/database.md)
- [Migraciones Flyway](backend-cav/src/main/resources/db/migration/README.md)
- [Servicio OCR](ocr-service/README.md)
- [Configuración de Spring Boot](backend-cav/src/main/resources/application.properties)
- [Build y despliegue de CAV](https://github.com/2402015-crypto/cav-frontend/blob/main/docs/server-deployment.md)
