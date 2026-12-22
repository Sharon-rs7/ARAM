import sys
from dotenv import load_dotenv
load_dotenv()

import os

import shutil
import tempfile
from fastapi import FastAPI, UploadFile, File, Form, HTTPException, Depends, Header
from typing import Optional
from app.auth import verify_internal_token

from app.schemas import ComplaintAnalyzeRequest, ChatAskRequest
from app.complaint_classifier import predict_category
from app.priority_predictor import predict_priority
from app.authority_recommender import recommend_authority
from app.document_recommender import recommend_documents
from app.chatbot_engine import ask_chatbot_engine
from app.ocr_engine import extract_ocr_text
from app.ocr.ocr_engine import extract_ocr_and_analyze_evidence
from app.document_verifier import verify_document_service
from app.ocr.document_classifier import document_classifier
from app.ocr.field_extractor import extract_document_fields
from app.services.telemetry_service import telemetry_service
from app.mongo_logger import log_ai_action, mongo_manager
from app.speech_to_text import transcribe_audio

from app.routers.health import router as health_router
from app.routers.train import router as train_router
from app.routers.analyze import router as analyze_router
from app.routers.language import router as language_router
from app.routers.speech import router as speech_router
from app.routers.rank import router as rank_router
from app.routers.ocr import router as ocr_router
from app.routers.sync import router as sync_router
from app.routers.case_assistant import router as case_assistant_router
from app.routers.telemetry import router as telemetry_router

app = FastAPI(title="ARAM AI Service")

app.include_router(health_router)
app.include_router(train_router)
app.include_router(analyze_router)
app.include_router(language_router)
app.include_router(speech_router)
app.include_router(rank_router)
app.include_router(ocr_router)
app.include_router(sync_router)
app.include_router(case_assistant_router)
app.include_router(telemetry_router)

@app.on_event("startup")
def startup_event():
    from app.worker import start_worker_thread
    start_worker_thread()

@app.on_event("shutdown")
def shutdown_event():
    mongo_manager.close()

@app.get("/")
def root():
    return {
        "service": "ARAM AI Service",
        "status": "online",
        "docs": "/docs",
        "endpoints": [
            "/complaint/analyze",
            "/chat/ask",
            "/documents/ocr",
            "/documents/verify",
            "/voice/transcribe",
            "/health"
        ]
    }

def get_relevant_context(context: dict, message: str) -> str:
    msg = message.lower()
    relevant = []
    
    # 1. Status history checks
    if any(k in msg for k in ["status", "state", "progress", "நிலை", "வளர்ச்சி", "நிலைமை"]):
        history = context.get("statusHistory", [])
        if history:
            latest = history[-1]
            relevant.append(f"Complaint Status: {latest.get('status')} (updated at {latest.get('timestamp')}). Note: {latest.get('note')}")
            
    # 2. Guide assignment checks
    if any(k in msg for k in ["guide", "helper", "assigned", "volunteer", "உதவியாளர்", "வழிகாட்டி"]):
        guide = context.get("guideAssignment", {})
        if guide.get("guideId"):
            relevant.append(f"Assigned Guide: {guide.get('guideName')} (ID: {guide.get('guideId')})")
        else:
            relevant.append("No Legal Guide is currently assigned to this complaint.")
            
    # 3. Required documents checks
    if any(k in msg for k in ["document", "proof", "aadhaar", "id", "பத்திரம்", "ஆவணம்"]):
        docs = context.get("requiredDocuments", [])
        if docs:
            relevant.append(f"Required Evidence Documents: {', '.join(docs)}")
            
    # 4. Department routing checks
    if any(k in msg for k in ["department", "authority", "office", "category", "routing", "பிரிவு", "அதிகாரி"]):
        dept = context.get("department", {})
        relevant.append(f"Recommended Authority Routing: {dept.get('label')} (Confidence: {dept.get('confidence')})")
        
    # If no specific keyword matches, provide a high-level summary
    if not relevant:
        relevant.append(f"Complaint ID: {context.get('complaintId')}")
        if context.get("summary"):
            relevant.append(f"Brief Case Summary: {context.get('summary')}")
        relevant.append(f"Triage Issues Detected: {', '.join(context.get('issues', []))}")
        
    return " | ".join(relevant)

@app.post("/chat/ask", dependencies=[Depends(verify_internal_token)])
@app.post("/chat", dependencies=[Depends(verify_internal_token)])
def chat_ask(
    request: ChatAskRequest,
    x_user_id: Optional[str] = Header(None, alias="X-User-Id"),
    x_user_role: Optional[str] = Header(None, alias="X-User-Role"),
    x_user_district: Optional[str] = Header(None, alias="X-User-District")
):
    try:
        user_role = x_user_role or request.userRole or "CITIZEN"
        user_id = x_user_id or "ANONYMOUS"
        user_district = x_user_district or "Coimbatore"

        # Check MongoDB context and enforce role authorization
        case_context_str = None
        if request.complaintId:
            from app.mongo_context import get_ai_context
            context = get_ai_context(str(request.complaintId))
            if context:
                # Role authorization checks
                if user_role == "SUPER_ADMIN":
                    pass
                elif user_role == "ADMIN":
                    if user_district and user_district.upper() != "GLOBAL":
                        ctx_region = context.get("regionId", "")
                        if not ctx_region or ctx_region.lower() != user_district.lower():
                            raise HTTPException(status_code=403, detail=f"Access denied: {user_district} Admin cannot access {ctx_region or 'other'} case context.")
                elif user_role in ["HELPER", "ADVOCATE", "GUIDE"]:
                    guide_id = str(context.get("guideAssignment", {}).get("guideId", ""))
                    if not guide_id or guide_id != user_id:
                        raise HTTPException(status_code=403, detail="Access denied: Guide is not assigned to this case.")
                else: # CITIZEN
                    ctx_citizen = str(context.get("citizenId", ""))
                    if not ctx_citizen or ctx_citizen != user_id:
                        raise HTTPException(status_code=403, detail="Access denied: You are not authorized to view this complaint.")
                
                # Retrieve question-relevant selective context
                case_context_str = get_relevant_context(context, request.message)

        res = ask_chatbot_engine(
            message=request.message,
            language=request.language,
            user_role=user_role,
            complaint_id=request.complaintId,
            case_context=case_context_str,
            session_id=request.sessionId or request.caseId or request.conversationId,
            citizen_context=request.citizenContext,
            complaint_custom_id=request.complaintCustomId,
            conversation_id=request.conversationId
        )
        
        # Log to Mongo
        log_ai_action("chatbot_logs", res)
        
        return res
    except HTTPException:
        raise
    except Exception as e:
        import traceback
        traceback.print_exc()
        raise HTTPException(status_code=500, detail="Internal AI processing error")

@app.post("/documents/ocr", dependencies=[Depends(verify_internal_token)])
def documents_ocr(
    file: UploadFile = File(...),
    complaintText: Optional[str] = Form(None),
    category: Optional[str] = Form(None)
):
    import time
    from app.config import settings
    from app.ocr.ocr_engine import mask_sensitive_data
    start_time = time.time()
    temp_dir = tempfile.gettempdir()
    temp_file_path = os.path.join(temp_dir, f"ocr_{uuid_filename(file.filename)}")
    max_bytes = settings.MAX_DOC_SIZE_MB * 1024 * 1024
    
    try:
        written = 0
        with open(temp_file_path, "wb") as buffer:
            while True:
                chunk = file.file.read(65536)
                if not chunk:
                    break
                written += len(chunk)
                if written > max_bytes:
                    raise HTTPException(status_code=413, detail=f"Document exceeds maximum allowed size of {settings.MAX_DOC_SIZE_MB}MB")
                buffer.write(chunk)
            
        ocr_res = extract_ocr_and_analyze_evidence(
            temp_file_path,
            filename=os.path.basename(file.filename or ""),
            complaint_context=complaintText or category or ""
        )
        exact_text = ocr_res.get("exactText") or ocr_res.get("rawText", "")
        masked_text = mask_sensitive_data(exact_text)
        doc_type = ocr_res.get("documentType", "General Supporting Document")
        
        latency_ms = int((time.time() - start_time) * 1000)
        
        telemetry_service.record_event(
            op_type="OCR",
            latency_ms=latency_ms,
            success=True,
            details={
                "documentType": doc_type,
                "legibilityScore": ocr_res.get("legibilityScore", 85),
                "datesFound": len(ocr_res.get("detectedDates", [])),
                "refsFound": len(ocr_res.get("detectedReferenceNumbers", []))
            }
        )
        
        res = {
            **ocr_res,
            "rawText": masked_text,
            "exactText": exact_text,
            "extractedText": masked_text,
            "ocrTextMasked": masked_text,
            "documentType": doc_type,
            "docTypeConfidence": ocr_res.get("docTypeConfidence", 0.92),
            "legibilityScore": ocr_res.get("legibilityScore", 85),
            "legibilityGrade": ocr_res.get("legibilityGrade", "High Quality / Clear"),
            "detectedDates": ocr_res.get("detectedDates", []),
            "detectedReferenceNumbers": ocr_res.get("detectedReferenceNumbers", []),
            "detectedParties": ocr_res.get("detectedParties", []),
            "sealOrSignatureDetected": ocr_res.get("sealOrSignatureDetected", False),
            "caseRelevance": ocr_res.get("legalRelevance") or ocr_res.get("caseRelevance", "Relevant Evidence"),
            "evidenceSummary": ocr_res.get("evidenceSummary", "Document processed."),
            "legalRelevance": ocr_res.get("legalRelevance", "Documentary proof for case triage."),
            "evidentiaryStrength": ocr_res.get("evidentiaryStrength", "STRONG"),
            "actionableAdvice": ocr_res.get("actionableAdvice", "Retain the original document securely."),
            "verificationStatus": "PROCESSED" if exact_text.strip() else "NEEDS_HUMAN_CONFIRMATION",
            "statutoryDisclaimer": "OCR and AI evidence analysis are administrative aids to assist legal volunteers and citizen filings."
        }
        
        log_payload = {k: v for k, v in res.items() if k != "exactText"}
        log_ai_action("document_ocr_logs", log_payload)
        return res
    except HTTPException:
        raise
    except Exception as e:
        latency_ms = int((time.time() - start_time) * 1000)
        telemetry_service.record_event(
            op_type="OCR",
            latency_ms=latency_ms,
            success=False,
            details={"error": str(e)}
        )
        raise HTTPException(status_code=500, detail="Document OCR processing failed")
    finally:
        try:
            if os.path.exists(temp_file_path):
                os.remove(temp_file_path)
        except OSError:
            pass

@app.post("/documents/verify", dependencies=[Depends(verify_internal_token)])
def documents_verify(
    file: UploadFile = File(...),
    expectedDocumentType: Optional[str] = Form("SUPPORTING_DOC"),
    complaintCategory: Optional[str] = Form("GENERAL")
):
    from app.config import settings
    from app.ocr.ocr_engine import mask_sensitive_data
    temp_dir = tempfile.gettempdir()
    temp_file_path = os.path.join(temp_dir, f"verify_{uuid_filename(file.filename)}")
    max_bytes = settings.MAX_DOC_SIZE_MB * 1024 * 1024
    
    try:
        written = 0
        with open(temp_file_path, "wb") as buffer:
            while True:
                chunk = file.file.read(65536)
                if not chunk:
                    break
                written += len(chunk)
                if written > max_bytes:
                    raise HTTPException(status_code=413, detail=f"Document exceeds maximum allowed size of {settings.MAX_DOC_SIZE_MB}MB")
                buffer.write(chunk)
            
        res = verify_document_service(temp_file_path, expectedDocumentType or "SUPPORTING_DOC", complaintCategory or "GENERAL")
        if isinstance(res, dict):
            raw_ocr = res.get("exactText") or res.get("ocrText") or res.get("ocrTextMasked") or ""
            if raw_ocr:
                res["ocrTextMasked"] = mask_sensitive_data(raw_ocr)
            log_payload = {k: v for k, v in res.items() if k not in ("exactText", "rawText", "extractedText")}
            log_ai_action("document_verification_logs", log_payload)
        return res
    except HTTPException:
        raise
    except Exception:
        raise HTTPException(status_code=500, detail="Document verification failed")
    finally:
        try:
            if os.path.exists(temp_file_path):
                os.remove(temp_file_path)
        except OSError:
            pass



def uuid_filename(filename: Optional[str]) -> str:
    import uuid
    safe_base = os.path.basename(filename or "upload.bin")
    ext = os.path.splitext(safe_base)[1].lower()
    allowed_exts = {".pdf", ".png", ".jpg", ".jpeg", ".webp", ".txt"}
    if ext not in allowed_exts:
        ext = ".bin"
    return f"{uuid.uuid4()}{ext}"
