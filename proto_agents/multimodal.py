"""Multimodal attachment intake: image resize/base64 + local RapidOCR + PDF text extraction."""
from __future__ import annotations

import base64
import io
from pathlib import Path
from typing import Any

MAX_UPLOAD_BYTES = 10 * 1024 * 1024  # 10 MB hard cap
MAX_IMAGE_DIM = 1024
MAX_OCR_CHARS = 4000
MAX_DOC_CHARS = 12000
MAX_PDF_PAGES = 5

_IMAGE_EXTS = {".png", ".jpg", ".jpeg", ".webp", ".bmp"}
_TEXT_EXTS = {".txt", ".md", ".csv"}

_ocr_engine = None


def _get_ocr():
    """Lazy RapidOCR singleton (local ONNX, zero network)."""
    global _ocr_engine
    if _ocr_engine is None:
        from rapidocr_onnxruntime import RapidOCR
        _ocr_engine = RapidOCR()
    return _ocr_engine


def _run_ocr_on_bytes(img_bytes: bytes) -> str:
    """Extract text lines from image bytes via local RapidOCR."""
    try:
        import numpy as np
        from PIL import Image

        with Image.open(io.BytesIO(img_bytes)) as im:
            rgb = im.convert("RGB")
            arr = np.array(rgb)
        result, _ = _get_ocr()(arr)
        if not result:
            return ""
        lines = [str(item[1]).strip() for item in result if len(item) >= 2 and str(item[1]).strip()]
        return "\n".join(lines)[:MAX_OCR_CHARS]
    except Exception:
        return ""


def _process_image(filename: str, raw_bytes: bytes) -> dict[str, Any]:
    from PIL import Image

    with Image.open(io.BytesIO(raw_bytes)) as im:
        rgb = im.convert("RGB")
        w, h = rgb.size
        if max(w, h) > MAX_IMAGE_DIM:
            rgb.thumbnail((MAX_IMAGE_DIM, MAX_IMAGE_DIM), Image.Resampling.LANCZOS)
        buf = io.BytesIO()
        rgb.save(buf, format="JPEG", quality=85)
        jpeg_bytes = buf.getvalue()
        final_w, final_h = rgb.size

    b64 = base64.b64encode(jpeg_bytes).decode("ascii")
    data_url = f"data:image/jpeg;base64,{b64}"
    ocr_text = _run_ocr_on_bytes(jpeg_bytes)
    summary = f"Image '{filename}' ({final_w}x{final_h})" + (
        f" — OCR extracted {len(ocr_text)} chars" if ocr_text else " — no printed text detected"
    )
    return {
        "kind": "image",
        "filename": filename,
        "image_data_url": data_url,
        "extracted_text": ocr_text,
        "summary": summary,
    }


def _process_pdf(filename: str, raw_bytes: bytes) -> dict[str, Any]:
    from pypdf import PdfReader

    reader = PdfReader(io.BytesIO(raw_bytes))
    n_pages = min(len(reader.pages), MAX_PDF_PAGES)
    parts: list[str] = []
    ocr_pages = 0

    for i in range(n_pages):
        page_text = (reader.pages[i].extract_text() or "").strip()
        if len(page_text) < 20:
            # Fallback to local PyMuPDF render + RapidOCR for scanned pages
            try:
                import fitz  # PyMuPDF

                doc = fitz.open(stream=raw_bytes, filetype="pdf")
                pix = doc[i].get_pixmap(dpi=150)
                png_bytes = pix.tobytes("png")
                doc.close()
                ocr_page = _run_ocr_on_bytes(png_bytes)
                if ocr_page:
                    page_text = ocr_page
                    ocr_pages += 1
            except Exception:
                pass
        if page_text:
            parts.append(f"[Page {i + 1}]\n{page_text}")

    joined = "\n\n".join(parts)[:MAX_DOC_CHARS]
    note = f", OCR on {ocr_pages} scanned page(s)" if ocr_pages else ""
    summary = f"PDF '{filename}' ({n_pages}/{len(reader.pages)} page(s) read{note}, {len(joined)} chars)"
    return {
        "kind": "pdf",
        "filename": filename,
        "image_data_url": None,
        "extracted_text": joined,
        "summary": summary,
    }


def _process_text(filename: str, raw_bytes: bytes) -> dict[str, Any]:
    text = raw_bytes.decode("utf-8", errors="replace").strip()[:MAX_DOC_CHARS]
    return {
        "kind": "text",
        "filename": filename,
        "image_data_url": None,
        "extracted_text": text,
        "summary": f"Text file '{filename}' ({len(text)} chars)",
    }


def process_attachment(filename: str, content_type: str, raw_bytes: bytes) -> dict[str, Any]:
    """Validate and process one uploaded attachment (image, PDF, or plain text)."""
    if not raw_bytes:
        raise ValueError(f"Uploaded file '{filename}' is empty.")
    if len(raw_bytes) > MAX_UPLOAD_BYTES:
        raise ValueError(
            f"Uploaded file '{filename}' exceeds the {MAX_UPLOAD_BYTES // (1024 * 1024)} MB limit."
        )

    ext = Path(filename or "").suffix.lower()
    ctype = (content_type or "").lower()

    if ctype.startswith("image/") or ext in _IMAGE_EXTS:
        return _process_image(filename, raw_bytes)
    if ctype == "application/pdf" or ext == ".pdf":
        return _process_pdf(filename, raw_bytes)
    if ctype.startswith("text/") or ext in _TEXT_EXTS:
        return _process_text(filename, raw_bytes)

    raise ValueError(
        f"Unsupported file type for '{filename}' ({content_type or ext}). "
        "Please upload a photo (JPG/PNG/WEBP), PDF, or TXT file."
    )
