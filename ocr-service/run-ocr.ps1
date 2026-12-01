param(
    [string]$HostAddress = '127.0.0.1',
    [int]$Port = 5000
)

$ErrorActionPreference = 'Stop'
$python = Join-Path $PSScriptRoot '.venv\Scripts\python.exe'

if (-not (Test-Path $python)) {
    throw "No existe el entorno Python OCR: $python. Créalo e instala requirements_python.txt."
}
if ($Port -lt 1 -or $Port -gt 65535) {
    throw "Puerto OCR inválido: $Port"
}

Push-Location $PSScriptRoot
try {
    & $python -m uvicorn app:app --host $HostAddress --port $Port
    if ($LASTEXITCODE -ne 0) {
        throw "El servicio OCR terminó con código $LASTEXITCODE."
    }
} finally {
    Pop-Location
}
