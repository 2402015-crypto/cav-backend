# CAV Backend

## Descripción

Servicio Spring Boot de CAV. Gestiona autenticación, autorización, persistencia, reglas operativas e integración con el servicio OCR. En producción, el mismo JAR sirve el build estático del frontend.

## Arquitectura

```mermaid
flowchart LR
    Browser["Navegador"] -->|HTTPS :8443 / HTTP dev :8080| Spring["Spring Boot + Spring Security"]
    Spring -->|JDBC| MySQL[("MySQL")]
    Spring -->|HTTP local :5000| OCR["FastAPI OCR"]
    Spring --> Static["Recursos Vue incluidos en el JAR"]
```

Los controladores delegan en servicios de aplicación y repositorios JPA. Spring Security mantiene sesiones sin estado; las solicitudes autenticadas incluyen un token JWT Bearer.

## Tecnologías

- Java 21 y Spring Boot 4.1.1.
- Maven Wrapper 3.9.16.
- Spring Security, Spring Data JPA, Hibernate y MySQL Connector/J.
- JJWT 0.12.7.
- Flyway incluido en el classpath; su activación depende del perfil/configuración.
- Springdoc OpenAPI 3.0.0.
- H2 para pruebas automatizadas.
- Python, FastAPI, FastALPR y ONNX Runtime para OCR; el servicio se documenta en `ocr-service/README.md`.

## Seguridad JWT

`POST /api/auth/login` valida la cuenta activa y la contraseña BCrypt almacenada, y responde con un JWT firmado y datos de usuario/rol. El token incluye el usuario, el identificador, nombre y rol; su duración predeterminada es 480 minutos (`JWT_EXPIRATION_MINUTES`). Las solicitudes protegidas lo envían como `Authorization: Bearer <token>`.

`JWT_SECRET` se suministra como configuración de runtime. Producción espera Base64 que, una vez decodificado, contenga al menos 32 bytes. No reutilizar el secreto de pruebas ni incorporarlo al repositorio, JAR, frontend o registros. La firma y vencimiento se validan en cada solicitud; las reglas de autorización asignan permisos según rol.

El logout informa al cliente que elimine su token; no existe revocación de JWT en el servidor.

## Configuración HTTPS

El perfil `prod` activa TLS en el puerto `8443` por defecto, limita protocolos a TLS 1.2/1.3 y usa un keystore PKCS12. `ProductionSslConfiguration` valida el archivo, la contraseña, el alias con clave privada, la cadena de certificado y la vigencia antes de completar la inicialización.

El certificado debe ser confiable para los dispositivos cliente y contener el DNS/IP de acceso en su SAN. `SERVER_SSL_ENABLED` debe permanecer en `true` en producción. La verificación de certificados de los scripts de validación no se omite.

## Configuración MySQL

La aplicación utiliza `DB_URL`, `DB_USERNAME` y `DB_PASSWORD`. La plantilla productiva configura MySQL local en `127.0.0.1:3307`, base `cav`, y usuario de aplicación `cav_app`. No usar `root` como cuenta JDBC de producción.

El instalador espera que el esquema exista antes de arrancar; `spring.jpa.hibernate.ddl-auto=validate` valida la estructura y no la crea. `cav.sql` es el script de inicialización del esquema. La plantilla `deploy/windows/cav-app-user.sql.example` concede `SELECT`, `INSERT`, `UPDATE` y `DELETE` únicamente sobre `cav.*`.

Las migraciones Flyway V1 y V2 están en `backend-cav/src/main/resources/db/migration`. Flyway está deshabilitado en `application-prod.properties`; no se aplican automáticamente en producción.

## Variables de entorno

Spring Boot no importa archivos `.env` por sí mismo. En el workspace actual, el orquestador local `C:\Sistemas\CAV\run-cav.ps1` importa `backend-cav/.env` al proceso; ese script está fuera de ambos repositorios. Una ejecución directa de Maven necesita que las variables estén disponibles en el entorno del proceso. Para WinSW, el instalador lee `C:\Servicios\CAV\.env.production` y escribe sus entradas en la configuración XML del servicio backend.

| Variable | Ámbito | Uso / valor por defecto |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | Runtime | `dev` en la plantilla local; `prod` en los servicios Windows. El perfil predeterminado del backend es `prod`. |
| `SERVER_ADDRESS` | Runtime | Dirección de escucha; plantilla `0.0.0.0`. |
| `SERVER_PORT` | Runtime | `8080` base/desarrollo; `8443` producción. |
| `SERVER_SSL_ENABLED` | Producción | Debe ser `true`. |
| `SERVER_SSL_KEY_STORE` | Producción | Ruta `file:` al PKCS12; el despliegue utiliza `C:\Servicios\CAV\cav-keystore.p12`. |
| `SERVER_SSL_KEY_STORE_PASSWORD` | Producción | Contraseña privada del keystore. |
| `SERVER_SSL_KEY_STORE_TYPE` | Producción | `PKCS12`. |
| `SERVER_SSL_KEY_ALIAS` | Producción | `cav`. |
| `DB_URL` | Runtime | URL JDBC de MySQL; producción exige `jdbc:mysql://127.0.0.1:3307/cav`. |
| `DB_USERNAME` | Runtime | Usuario JDBC; producción exige cuenta distinta de `root`. |
| `DB_PASSWORD` | Runtime | Contraseña JDBC; no incluir en el repositorio. |
| `FLYWAY_ENABLED` | Runtime | `false` por defecto; producción fuerza `false`. |
| `CORS_ALLOWED_ORIGINS` | Runtime | Orígenes exactos separados por coma; vacío en producción same-origin. |
| `JWT_SECRET` | Runtime | Secreto HMAC; producción exige Base64 con al menos 32 bytes decodificados. |
| `JWT_EXPIRATION_MINUTES` | Runtime | `480` minutos. |
| `APP_TIME_ZONE` | Runtime | `America/Cancun`. |
| `OCR_BASE_URL` | Runtime | `http://localhost:5000` dev; `http://127.0.0.1:5000` prod. |
| `OCR_CONNECT_TIMEOUT_MS` | Runtime | `2000` ms. |
| `OCR_READ_TIMEOUT_MS` | Runtime | `30000` ms. |
| `LOG_FILE` | Producción | `C:\Servicios\CAV\logs\cav.log`. |
| `LOG_LEVEL` / `APP_LOG_LEVEL` | Producción | `INFO`. |
| `LOG_MAX_FILE_SIZE` | Producción | `20MB`. |
| `LOG_MAX_HISTORY` | Producción | `30`. |
| `LOG_TOTAL_SIZE_CAP` | Producción | `1GB`. |

Las plantillas son `backend-cav/.env.example` y `deploy/windows/.env.production.example` en el repositorio frontend. Los valores reales se configuran localmente; no se publican en la documentación.

## Estructura del proyecto

```text
cav-backend/
├── backend-cav/
│   ├── src/main/java/mx/hotel/backend_cav/
│   │   ├── config/ controller/ dto/ entity/
│   │   ├── exception/ middleware/ repository/
│   │   ├── security/ service/
│   │   └── BackendCavApplication.java
│   ├── src/main/resources/
│   ├── src/test/java/
│   ├── pom.xml
│   └── mvnw.cmd
├── ocr-service/
│   ├── app.py
│   ├── detector.py
│   ├── requirements.txt
│   ├── requirements_python.txt
│   └── run-ocr.ps1
└── cav.sql
```

## Compilación

Desde `backend-cav`:

```powershell
.\mvnw.cmd --batch-mode clean verify
```

El build integrado que incorpora el frontend se ejecuta con `.\build-cav.ps1` desde la raíz de `cav-frontend`; crea `backend-cav/target/cav.jar` en el repositorio backend hermano. El JAR requiere Java 21 para su ejecución.

## Ejecución

Para desarrollo local, prepara la base `cav` y las variables de entorno requeridas. El archivo `backend-cav/.env` no se carga automáticamente al ejecutar Maven; el orquestador local del workspace sí lo importa. Con las variables ya disponibles en el proceso, ejecuta:

```powershell
.\mvnw.cmd -Dspring-boot.run.profiles=dev spring-boot:run
```

El backend de desarrollo utiliza `http://localhost:8080`. `application-test.properties` utiliza H2 en memoria con esquema `create-drop`; las pruebas no dependen de la base MySQL de desarrollo.

En producción, el perfil `prod` escucha por HTTPS en `8443`. Swagger/OpenAPI está deshabilitado en ese perfil. El health de Actuator expone estado sin detalles de dependencias.

## Servicios Windows

Los scripts versionados de servicios están en `cav-frontend/deploy/windows`, en el repositorio frontend. El instalador espera que `C:\Servicios\CAV` contenga el JAR, `.env.production`, keystore y `ocr-service/app.py` más `requirements_python.txt`.

El procedimiento completo para compilar en la máquina de desarrollo, preparar el paquete de transferencia e instalar o actualizar en el servidor está en [Cambios y despliegue en Windows Server](https://github.com/2402015-crypto/cav-frontend/blob/main/docs/server-deployment.md).

| Servicio | Ejecutable | Puerto | Dependencia |
|---|---|---:|---|
| `CavOcrService` | Python del entorno `.venv`, Uvicorn con un worker | `127.0.0.1:5000` | No tiene dependencia de WinSW declarada. |
| `CavBackendService` | Java 21 con `cav.jar` y perfil `prod` | HTTPS `8443` por defecto | Depende del servicio MySQL local detectado por el instalador. |

`install-cav-services.ps1` requiere PowerShell elevado, valida JAR/frontend, Java, keystore, cuenta MySQL y secreto JWT; crea el entorno OCR si falta, instala dependencias fijadas y descarga WinSW 2.14.2 verificando SHA-256. Los servicios quedan en inicio automático y WinSW reinicia ante fallo con una espera de 10 segundos. El instalador crea una regla para TCP/8443 limitada a perfiles Domain/Private y la subred local; no abre 3307 ni 5000.

Comandos de operación desde el directorio de despliegue:

```powershell
.\install-cav-services.ps1
.\start-cav.ps1
.\check-cav.ps1
.\restart-cav.ps1
.\stop-cav.ps1
.\remove-cav-services.ps1
```

`remove-cav-services.ps1` desinstala los servicios y elimina la regla de firewall de CAV; conserva la aplicación, configuración, datos y logs.

## Despliegue

1. Crear o restaurar la base `cav` desde `cav.sql` usando una cuenta DBA; el esquema no se genera en el arranque.
2. Crear el usuario `cav_app` según `deploy/windows/cav-app-user.sql.example`, sustituyendo localmente el marcador por una contraseña aleatoria de al menos 32 caracteres.
3. Generar el JAR integrado con `build-cav.ps1` y copiarlo a `C:\Servicios\CAV\cav.jar`.
4. Copiar el código OCR y `requirements_python.txt` a `C:\Servicios\CAV\ocr-service`; instalar Java 21, Python 3.11+ y MySQL como servicio local.
5. Instalar el certificado PKCS12 como `C:\Servicios\CAV\cav-keystore.p12`, con alias `cav`, y proteger su acceso.
6. Copiar los scripts de `deploy/windows` al directorio de servicio y preparar `.env.production` desde `.env.production.example`. Configurar secretos localmente; no versionar ni registrar sus valores.
7. Ejecutar `install-cav-services.ps1` en una consola elevada y validar con `check-cav.ps1`.

El instalador protege `.env.production` y los XML de WinSW con ACL para SYSTEM y Administradores. El XML contiene las variables del servicio, incluidos valores sensibles, como texto plano protegido por ACL; el flujo no cifra esos valores ni usa un gestor externo de secretos. La aplicación no incorpora secretos al JAR. Para actualizar, detener `CavBackendService`, respaldar la base, reemplazar el JAR, iniciar el servicio y comprobar health/login. No reemplazar `.env.production` privado al actualizar binarios.

## Logs

- La aplicación escribe en `C:\Servicios\CAV\logs\cav.log` por defecto.
- Logback usa archivos rotados y comprimidos; tamaño máximo predeterminado `20MB`, historial `30` y límite total `1GB`.
- WinSW escribe la salida de cada servicio en `C:\Servicios\CAV\logs\CavBackendService` y `...\CavOcrService`; la configuración de servicio reinicia estos logs al iniciar.
- `LOG_FILE`, `LOG_LEVEL`, `APP_LOG_LEVEL`, `LOG_MAX_FILE_SIZE`, `LOG_MAX_HISTORY` y `LOG_TOTAL_SIZE_CAP` permiten ajustar el logging de Spring.
- No habilitar trazas detalladas ni registrar valores secretos en producción.

## Solución de problemas

| Síntoma | Diagnóstico |
|---|---|
| Servicio figura `Running`, pero 8443 no escucha | El estado de WinSW no confirma el arranque de Spring. Revisar `cav.log` y el primer error de inicialización. |
| `Access denied` de JDBC | Verificar `DB_USERNAME`/`DB_PASSWORD`, host MySQL (`localhost` y `127.0.0.1` son cuentas distintas en MySQL) y grants sobre `cav.*`. Confirmar que el XML del servicio coincide con `.env.production`. |
| Error al abrir TLS | Verificar ruta, contraseña, formato PKCS12, alias con clave privada y vigencia; confirmar SAN y confianza del certificado en el dispositivo. |
| JWT rechaza la configuración | En producción, `JWT_SECRET` debe ser Base64 válido y decodificar al menos 32 bytes. La plantilla no es un secreto válido de runtime. |
| OCR no responde | Confirmar `CavOcrService`, `OCR_BASE_URL=http://127.0.0.1:5000` y respuesta de `/health`. |
| Frontend no está en el JAR | Volver a ejecutar el build integrado y verificar que el JAR contiene `BOOT-INF/classes/static/index.html`. |
| Health no es `UP` | Revisar conexión a MySQL, logs y configuración de la base. `check-cav.ps1` conserva validación TLS normal. |

## Mantenimiento

### Respaldo

Usar una cuenta de backup distinta de `cav_app`. La opción `-p` solicita la contraseña de forma interactiva:

```powershell
New-Item -ItemType Directory -Force C:\Servicios\CAV\backups | Out-Null
mysqldump.exe -h 127.0.0.1 -u cav_backup -p --single-transaction `
  --routines --triggers --events cav `
  --result-file="C:\Servicios\CAV\backups\cav-$(Get-Date -Format yyyyMMdd-HHmmss).sql"
```

### Restauración

Probar primero en una base aislada. Para producción, detener `CavBackendService`, verificar el destino, restaurar el dump con una cuenta DBA, confirmar esquema y permisos y reiniciar el servicio. Ejecutar el script de inicialización `cav.sql` no restaura los datos operativos.

### Migraciones y cuentas

Las migraciones Flyway se versionan en `src/main/resources/db/migration`; el README del directorio describe el alcance de V1/V2 y la configuración actual. Producción mantiene Flyway deshabilitado y `ddl-auto=validate`. La V2 incorpora un usuario semilla de pruebas; verificar que no quede activo en producción.

### Verificación posterior

Ejecutar `check-cav.ps1` desde `C:\Servicios\CAV`. El script valida servicios, OCR, listener HTTPS, health de Spring/MySQL, página frontend y, si se solicita, autenticación JWT y dashboard. La comprobación de login necesita un usuario administrador CAV; no requiere credenciales de MySQL en la consola.
