import os
import shutil
import tempfile
import uuid
from fastapi import APIRouter, UploadFile, File, HTTPException, status, Depends
from app.auth import verify_internal_token
from app.services.ocr_queue import ocr_job_store

router = APIRouter(prefix="/documents/ocr", tags=["Async OCR Job Queue"], dependencies=[Depends(verify_internal_token)])

ALLOWED_OCR_EXTENSIONS = {".png", ".jpg", ".jpeg", ".webp", ".bmp", ".tiff", ".tif", ".pdf"}
MAX_OCR_ASYNC_BYTES = 25 * 1024 * 1024

@router.post("/async", status_code=status.HTTP_202_ACCEPTED)
def enqueue_ocr_job(file: UploadFile = File(...)):
    if not file or not file.filename:
        raise HTTPException(status_code=400, detail="Invalid file upload")

    safe_name = os.path.basename(file.filename)
    _, ext = os.path.splitext(safe_name)
    ext_lower = ext.lower()
    if ext_lower not in ALLOWED_OCR_EXTENSIONS:
        raise HTTPException(status_code=400, detail="Unsupported document type for OCR")

    temp_dir = tempfile.gettempdir()
    unique_name = f"async_ocr_{uuid.uuid4().hex}{ext_lower}"
    temp_file_path = os.path.join(temp_dir, unique_name)

    try:
        total_bytes = 0
        with open(temp_file_path, "wb") as buffer:
            while True:
                chunk = file.file.read(1024 * 1024)
                if not chunk:
                    break
                total_bytes += len(chunk)
                if total_bytes > MAX_OCR_ASYNC_BYTES:
                    raise HTTPException(status_code=413, detail="Uploaded document exceeds 25 MB limit")
                buffer.write(chunk)

        job_id = ocr_job_store.create_job(safe_name)
        ocr_job_store.enqueue_job(job_id, temp_file_path)

        return {
            "jobId": job_id,
            "status": "PROCESSING",
            "message": "OCR job enqueued successfully. Poll /documents/ocr/status/{job_id} for results."
        }
    except HTTPException:
        if os.path.exists(temp_file_path):
            os.remove(temp_file_path)
        raise
    except Exception as e:
        if os.path.exists(temp_file_path):
            os.remove(temp_file_path)
        raise HTTPException(status_code=500, detail=f"Failed to enqueue OCR job: {str(e)}")

@router.get("/status/{job_id}")
def get_ocr_job_status(job_id: str):
    job = ocr_job_store.get_job(job_id)
    if not job:
        raise HTTPException(status_code=404, detail=f"OCR job '{job_id}' not found")
    return job
