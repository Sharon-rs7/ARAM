from fastapi import APIRouter
from app.config import settings
from app.mongo_logger import mongo_manager
from app.ocr.ocr_engine import easyocr_available
from app.speech_to_text import has_whisper
from app.services.deepgram_service import deepgram_service
from app.services.embedding_service import embedding_service
from rag.retrieval.retriever import legal_retriever
from rag.retrieval.bm25_indexer import bm25_indexer
from llm.gemini_provider import gemini_provider
from llm.llm_router import llm_router
from app.conversation_manager import has_redis

router = APIRouter()


@router.get("/health")
def health():
    mongodb_status = "disconnected"
    db = mongo_manager.get_db()
    if db is not None:
        try:
            mongo_manager.client.admin.command("ping")
            mongodb_status = "connected"
        except Exception:
            mongodb_status = "failed"

    whisper_status = "loaded" if has_whisper else "not_loaded"
    deepgram_status = "active" if deepgram_service.is_available() else "disabled"
    ocr_status = "loaded" if easyocr_available else "not_loaded"

    idx_stats = legal_retriever.get_index_stats()
    emb_available = embedding_service.is_model_loaded()
    retrieval_mode = idx_stats["retrievalMode"]
    vector_status = (
        "connected"
        if (legal_retriever.is_ready() and idx_stats["hasNonZeroEmbeddings"])
        else ("bm25_fallback_only" if bm25_indexer.is_indexed else "disconnected")
    )

    gemini_diag = gemini_provider.health_check()
    redis_status = "connected" if has_redis else "in_memory"

    return {
        "service": "aram-ai",
        "pipelineReady": legal_retriever.is_ready(),
        "status": "healthy" if mongodb_status == "connected" else "degraded",
        "rag": {
            "ready": legal_retriever.is_ready(),
            "documentCount": idx_stats["loadedDocumentCount"],
            "loadedDocumentCount": idx_stats["loadedDocumentCount"],
            "indexedChunkCount": idx_stats["indexedChunkCount"],
            "embeddingDimension": idx_stats["embeddingDimension"],
            "embeddingAvailable": emb_available,
            "embeddingModelState": embedding_service.status,
            "hasNonZeroEmbeddings": idx_stats["hasNonZeroEmbeddings"],
            "retrievalMode": retrieval_mode,
            "bm25Indexed": bm25_indexer.is_indexed,
            "vectorStore": vector_status,
            "sourceBreakdown": idx_stats["sourceBreakdown"],
        },
        "llm": {
            "gemini": gemini_diag.get("status", "unconfigured"),
            "geminiConfigured": bool(gemini_diag.get("configured", False)),
            "primary": llm_router.primary_name,
            "fallback": llm_router.fallback_name,
            "groundingValidator": "active",
        },
        "stt": {
            "engine": settings.STT_ENGINE,
            "deepgram": deepgram_status,
            "deepgramModel": settings.DEEPGRAM_MODEL,
            "whisperFallback": whisper_status,
        },
        "whisper": whisper_status,
        "ocr": ocr_status,
        "mongodb": mongodb_status,
        "redis": redis_status,
    }
