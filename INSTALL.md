# Instalacion de cav-backend

## Produccion

Para empaquetar el frontend dentro del JAR y desplegar en Windows Server, sigue las guias
de `../cav-frontend/INSTALACION_CAV.md`, `../cav-frontend/DESPLIEGUE_CAV.md` y
`../cav-frontend/requerimientos_cav.md`. Esta guia conserva los pasos de desarrollo local.

## 1. Java 21

Instala un JDK 21 y configura `JAVA_HOME`. Verifica:

```powershell
java --version
```

## 2. Maven

El repositorio incluye Maven Wrapper. En Windows se recomienda:

```powershell
Set-Location .\backend-cav
.\mvnw.cmd --version
```

No es necesario instalar Maven globalmente si el wrapper funciona.

## 3. MySQL 8

Instala MySQL 8 y crea una base de datos para desarrollo:

```sql
CREATE DATABASE cav CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

No guardes contrasenas en scripts versionados.

## 4. Configuracion del backend

Copia la plantilla y define las variables en tu entorno local:

```powershell
Set-Location .\backend-cav
Copy-Item .env.example .env
```

Variables principales:

```dotenv
SPRING_PROFILES_ACTIVE=dev
SERVER_PORT=8080
SERVER_ADDRESS=0.0.0.0
DB_URL=jdbc:mysql://localhost:3306/cav?serverTimezone=America/Cancun&useSSL=false&allowPublicKeyRetrieval=true
DB_USERNAME=root
DB_PASSWORD=
FLYWAY_ENABLED=false
CORS_ALLOWED_ORIGINS=http://localhost:5173,http://127.0.0.1:5173
JWT_SECRET=replace-with-a-long-random-secret
JWT_EXPIRATION_MINUTES=480
OCR_BASE_URL=http://localhost:5000
OCR_CONNECT_TIMEOUT_MS=2000
OCR_READ_TIMEOUT_MS=30000
```

El perfil por defecto del JAR es `prod`; para desarrollo establece `SPRING_PROFILES_ACTIVE=dev`.
Spring Boot no carga `.env` directamente: el archivo es importado por el script local
`C:\Sistemas\CAV\run-cav.ps1`. El JWT dura 8 horas desde el inicio de sesión; el frontend
conserva la sesión al cerrar y volver a abrir la página.

En ambientes compartidos de desarrollo usa un `JWT_SECRET` temporal. En produccion usa uno
aleatorio y unico; nunca uses los valores de este ejemplo. Para una base nueva, revisa las
migraciones de `src/main/resources/db/migration` antes de activar Flyway.

## 5. Ejecutar Spring Boot

```powershell
.\mvnw.cmd clean verify
.\mvnw.cmd -Dspring-boot.run.profiles=dev spring-boot:run
```

Endpoints utiles:

- API: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- Health: `http://localhost:8080/actuator/health`

## 6. Configurar OCR

Desde la raiz de `cav-backend`:

```powershell
Set-Location ..\ocr-service
py -3.11 -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install --upgrade pip
python -m pip install -r requirements_python.txt
```

Coloca las imagenes de prueba en `ocr-service/imagenes/` y ejecuta:

```powershell
python detector.py
```

El script genera resultados en `Candidatos_FastALPR/` e `Historiales/`; ambas carpetas estan excluidas de Git. El endpoint OCR configurado en `OCR_BASE_URL` debe corresponder al servicio que consuma el backend.

Para levantar el servicio OCR HTTP usado por el backend:

```powershell
Set-Location ..\ocr-service
.\run-ocr.ps1 -HostAddress 127.0.0.1 -Port 5000
```

El endpoint de salud es `http://localhost:5000/health` y el backend consume `POST /v1/ocr/recognize`.
