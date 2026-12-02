import logging
import re
import tempfile
import time
from pathlib import Path

import cv2
from fast_alpr import ALPR
from fastapi import FastAPI, HTTPException, Request
from starlette.concurrency import run_in_threadpool

app = FastAPI(title="CAV OCR Service", version="1.0.0")
alpr = ALPR()
LOGGER = logging.getLogger(__name__)
MAX_IMAGE_BYTES = 10 * 1024 * 1024
MAX_IMAGE_PIXELS = 20_000_000
IMAGE_SUFFIXES = {"image/jpeg": ".jpg", "image/png": ".png"}


def normalize_plate(value: str | None) -> str | None:
    if not value:
        return None
    normalized = re.sub(r"[^A-Z0-9-]", "", value.upper())
    return normalized or None


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}


def recognize_image(contents: bytes, suffix: str, started: float) -> dict:
    with tempfile.TemporaryDirectory(prefix="cav-ocr-") as temporary_directory:
        temporary_path = Path(temporary_directory) / f"capture{suffix}"
        temporary_path.write_bytes(contents)
        frame = cv2.imread(str(temporary_path))
        if frame is None:
            return {
                "detectada": False,
                "mensaje": "La imagen no pudo ser leída.",
                "tiempoProcesamientoMs": round((time.perf_counter() - started) * 1000),
            }

        height, width = frame.shape[:2]
        if width * height > MAX_IMAGE_PIXELS:
            raise HTTPException(status_code=413, detail="La resolución de la imagen excede el límite permitido.")

        LOGGER.info("Captura OCR recibida: %sx%s, %s bytes", width, height, len(contents))
        upscaled = cv2.resize(frame, None, fx=2, fy=2, interpolation=cv2.INTER_CUBIC)
        upscaled_path = Path(temporary_directory) / "capture-upscaled.jpg"
        cv2.imwrite(str(upscaled_path), upscaled, [cv2.IMWRITE_JPEG_QUALITY, 95])

        sharpened = cv2.detailEnhance(upscaled, sigma_s=10, sigma_r=0.15)
        enhanced_path = Path(temporary_directory) / "capture-enhanced.jpg"
        cv2.imwrite(str(enhanced_path), sharpened, [cv2.IMWRITE_JPEG_QUALITY, 95])

        all_results = []
        processed_variants = 0
        for candidate_path in (temporary_path, upscaled_path, enhanced_path):
            candidate_results = alpr.predict(str(candidate_path)) or []
            all_results.extend(candidate_results)
            processed_variants += 1
            if any(
                normalize_plate(getattr(getattr(result, "ocr", None), "text", None))
                for result in candidate_results
            ):
                break

        LOGGER.info("Resultados OCR: %s en %s variantes", len(all_results), processed_variants)
        if not all_results:
            return {
                "detectada": False,
                "mensaje": "No se detectó una placa en la imagen.",
                "tiempoProcesamientoMs": round((time.perf_counter() - started) * 1000),
            }

        best = next(
            (
                result
                for result in all_results
                if normalize_plate(getattr(getattr(result, "ocr", None), "text", None))
            ),
            None,
        )
        if best is None:
            return {
                "detectada": False,
                "mensaje": "La placa no pudo ser interpretada.",
                "tiempoProcesamientoMs": round((time.perf_counter() - started) * 1000),
            }

        plate = normalize_plate(getattr(getattr(best, "ocr", None), "text", None))
        detection = getattr(best, "detection", None)
        ocr = getattr(best, "ocr", None)
        return {
            "detectada": True,
            "placa": plate,
            "confianzaDetectada": getattr(detection, "confidence", None),
            "regionDetectada": getattr(ocr, "region", None),
            "tiempoProcesamientoMs": round((time.perf_counter() - started) * 1000),
        }


@app.post("/v1/ocr/recognize")
async def recognize(request: Request) -> dict:
    started = time.perf_counter()
    content_type = request.headers.get("content-type", "image/jpeg").split(";", 1)[0].strip().lower()
    suffix = IMAGE_SUFFIXES.get(content_type)
    if suffix is None:
        raise HTTPException(status_code=415, detail="Solo se aceptan imágenes JPEG o PNG.")

    chunks = []
    total_bytes = 0
    async for chunk in request.stream():
        total_bytes += len(chunk)
        if total_bytes > MAX_IMAGE_BYTES:
            raise HTTPException(status_code=413, detail="La imagen excede el límite de 10 MB.")
        chunks.append(chunk)

    contents = b"".join(chunks)
    if not contents:
        return {
            "detectada": False,
            "mensaje": "La imagen de la placa está vacía.",
            "tiempoProcesamientoMs": round((time.perf_counter() - started) * 1000),
        }
    return await run_in_threadpool(recognize_image, contents, suffix, started)
