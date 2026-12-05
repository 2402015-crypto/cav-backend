# CAV OCR Service

## Descripción

Servicio local de reconocimiento de placas utilizado por el backend CAV. Recibe imágenes JPEG o PNG, ejecuta detección y OCR con FastALPR y devuelve el resultado junto con la duración y metadatos disponibles.

## Arquitectura

```mermaid
flowchart LR
    Backend["Spring Boot"] -->|HTTP local :5000| FastAPI["FastAPI"]
    FastAPI --> Decode["OpenCV: decodificación y variantes"]
    Decode --> ALPR["FastALPR"]
    ALPR --> Runtime["ONNX Runtime"]
    Runtime --> Model["Modelos de detección y OCR"]
    FastAPI --> Response["JSON de resultado"]
```

En producción, `CavOcrService` ejecuta Uvicorn con un worker en `127.0.0.1:5000`. El proceso OCR no accede directamente a MySQL; el backend conserva los intentos y resultados.

## FastALPR

`app.py` crea una instancia de `ALPR()` al importar la aplicación. La imagen se analiza inicialmente en su formato original. Si no se obtiene texto de placa, el servicio procesa variantes ampliadas 2× con interpolación cúbica y mejoradas con `cv2.detailEnhance`; detiene la iteración cuando encuentra texto normalizable. Las placas devueltas se normalizan a mayúsculas y se filtran a letras, números y guion.

La selección de modelos corresponde a los valores predeterminados de FastALPR en el código actual. La primera inicialización puede requerir que los pesos estén disponibles localmente o que el entorno pueda obtenerlos.

## FastAPI

La aplicación define los siguientes recursos:

| Método y ruta | Función |
|---|---|
| `GET /health` | Devuelve `{"status":"ok"}`. |
| `POST /v1/ocr/recognize` | Recibe el cuerpo binario de una imagen JPEG/PNG y devuelve el resultado OCR. |

La petición de OCR utiliza el tipo de contenido `image/jpeg` o `image/png`, no un formulario multipart. El backend transforma la carga recibida del navegador antes de llamar a este servicio.

## ONNX Runtime

Las dependencias fijan `onnxruntime==1.31.1`. El servicio usa el proveedor CPU por la dependencia instalada; no configura CUDA ni requiere GPU.

## Dependencias

`requirements_python.txt` fija las dependencias directas:

| Paquete | Versión |
|---|---:|
| `fast-alpr[onnx]` | `0.4.0` |
| `onnxruntime` | `1.31.1` |
| `opencv-python-headless` | `5.0.0.93` |
| `fastapi` | `0.162.0` |
| `uvicorn[standard]` | `0.54.0` |

`requirements.txt` delega a `requirements_python.txt`. Se requiere Python 3.11 o posterior según la validación del instalador Windows y las dependencias fijadas.

## Variables de entorno

`app.py` no define variables de entorno de aplicación. Host y puerto se pasan como argumentos al lanzador local o al proceso Uvicorn del servicio.

| Parámetro | Valor por defecto | Fuente |
|---|---|---|
| Host | `127.0.0.1` | `run-ocr.ps1 -HostAddress`; WinSW productivo usa el mismo host. |
| Puerto | `5000` | `run-ocr.ps1 -Port`; WinSW productivo usa el mismo puerto. |
| Máximo de carga | `10 MiB` | Constante `MAX_IMAGE_BYTES` en `app.py`. |
| Máximo de resolución | `20 000 000` píxeles | Constante `MAX_IMAGE_PIXELS` en `app.py`. |

## Estructura

```text
ocr-service/
├── app.py
├── detector.py
├── requirements.txt
├── requirements_python.txt
└── run-ocr.ps1
```

`detector.py` es una herramienta independiente de procesamiento local; el servicio HTTP se implementa en `app.py`. Directorios de imágenes y resultados locales no forman parte del contrato del servicio.

## Ejecución

Desde la carpeta `ocr-service`, crea un entorno dedicado e instala las dependencias:

```powershell
py -3.11 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r .\requirements_python.txt
.\.venv\Scripts\python.exe -m pip check
```

Inicia la API localmente:

```powershell
.\run-ocr.ps1
```

El lanzador exige `.venv\Scripts\python.exe`; por defecto ejecuta `uvicorn app:app --host 127.0.0.1 --port 5000`. Los parámetros `-HostAddress` y `-Port` permiten reemplazar la dirección y el puerto.

## Servicio Windows

El instalador `cav-frontend/deploy/windows/install-cav-services.ps1` crea el entorno virtual si falta, instala `requirements_python.txt` e instala `CavOcrService` mediante WinSW. El servicio ejecuta Uvicorn con un worker, inicio automático y política de reinicio. El despliegue espera los archivos OCR bajo `C:\Servicios\CAV\ocr-service`; el puerto 5000 permanece en loopback.

## Endpoint `/health`

Comprueba localmente la disponibilidad del proceso:

```powershell
Invoke-RestMethod http://127.0.0.1:5000/health
```

Respuesta esperada:

```json
{"status":"ok"}
```

La respuesta acredita que la aplicación responde; no mide la precisión del modelo ni el éxito de una inferencia.

## Endpoint OCR

`POST /v1/ocr/recognize` acepta bytes JPEG/PNG sin multipart, con `Content-Type` correspondiente. El cuerpo vacío devuelve `detectada: false`; archivos mayores a 10 MiB o imágenes de más de 20 MP se rechazan. Otros tipos de contenido reciben HTTP 415. El resultado incluye el indicador de detección, placa cuando existe, confianza de detección, región, tiempo de procesamiento y/o mensaje explicativo.

El código guarda temporalmente la imagen y variantes durante el procesamiento y las elimina al cerrar el directorio temporal. El servicio retorna un resultado no detectado cuando no encuentra una placa interpretable; el backend registra el intento OCR.

## Logs

La aplicación utiliza el logger de Python/Uvicorn. En producción, WinSW redirige stdout/stderr a `C:\Servicios\CAV\logs\CavOcrService`; la configuración actual reinicia la salida del wrapper al inicio del servicio. No se configuran archivos de log propios en `app.py`.

## Diagnóstico

| Síntoma | Comprobación |
|---|---|
| No inicia el lanzador | Confirmar que existe `.venv\Scripts\python.exe` y que `pip check` no reporta incompatibilidades. |
| El backend no conecta | Verificar el servicio y `OCR_BASE_URL=http://127.0.0.1:5000` en la configuración backend. |
| `/health` no responde | Revisar estado de `CavOcrService`, logs WinSW y listener local del puerto 5000. |
| HTTP 415 | Enviar `Content-Type: image/jpeg` o `image/png`. |
| HTTP 413 | Reducir la carga a 10 MiB o menos y resolución a 20 MP o menos. |
| No se detecta la placa | Validar enfoque, iluminación y encuadre; la respuesta puede ser no detectada y aun así es una respuesta válida del servicio. |
| Primera inferencia lenta o falla al cargar modelos | Revisar disponibilidad de modelos/cache y conectividad requerida para obtener los pesos. |

El servicio no configura autenticación propia. En el despliegue actual se restringe a loopback y se consume desde el backend local; no exponerlo directamente a redes de usuarios.
