import os
import numpy as np
from typing import List, Optional

# Prevent transformers from eagerly importing TensorFlow/Keras 3 when using PyTorch SentenceTransformers
os.environ.setdefault("USE_TF", "0")
os.environ.setdefault("TRANSFORMERS_NO_TF", "1")
os.environ.setdefault("USE_TORCH", "1")


class EmbeddingService:
    def __init__(self):
        self.model = None
        self.model_name = "paraphrase-multilingual-MiniLM-L12-v2"
        self.dimension = 384
        self.status = "not_loaded"
        self.last_error: Optional[str] = None
        # Lazy by default so FastAPI binds port 8000 quickly; set EMBEDDINGS_PRELOAD=true to warm at import
        if os.getenv("EMBEDDINGS_PRELOAD", "false").lower() in ("1", "true", "yes"):
            self._load_model()

    def _load_model(self):
        if self.model is not None:
            return
        self.status = "loading"
        print(f"[EMBEDDINGS] Loading SentenceTransformer singleton model '{self.model_name}' (USE_TF={os.environ.get('USE_TF')})...")
        try:
            from sentence_transformers import SentenceTransformer
            try:
                self.model = SentenceTransformer(self.model_name, local_files_only=True)
            except Exception:
                self.model = SentenceTransformer(self.model_name)
            _ = self.model.encode(["warmup query"], normalize_embeddings=True)
            self.status = "loaded"
            self.last_error = None
            print(f"[EMBEDDINGS] SentenceTransformer '{self.model_name}' loaded successfully.")
        except Exception as e:
            self.last_error = f"{type(e).__name__}: {e}"
            print(f"[EMBEDDINGS WARNING] Could not load SentenceTransformer: {self.last_error}")
            self.model = "fallback"
            self.status = "fallback_error"

    def ensure_loaded(self) -> bool:
        if self.model is None:
            self._load_model()
        return self.is_model_loaded()

    def is_model_loaded(self) -> bool:
        return self.model is not None and self.model != "fallback"

    def encode(self, texts: List[str], allow_lazy_load: bool = True) -> np.ndarray:
        if not texts:
            return np.zeros((0, self.dimension), dtype=np.float32)
        if allow_lazy_load and self.model is None:
            self._load_model()
        if not self.is_model_loaded():
            return np.zeros((len(texts), self.dimension), dtype=np.float32)
        try:
            return self.model.encode(texts, convert_to_numpy=True, normalize_embeddings=True)
        except Exception as e:
            self.last_error = f"{type(e).__name__}: {e}"
            print(f"[EMBEDDINGS ERROR] Encoding failed: {self.last_error}")
            return np.zeros((len(texts), self.dimension), dtype=np.float32)

    def compute_similarity(self, text1: str, text2: str) -> float:
        if not text1 or not text2:
            return 0.0
        vecs = self.encode([text1, text2])
        if vecs.shape[0] < 2:
            return 0.0
        return float(np.dot(vecs[0], vecs[1]))


embedding_service = EmbeddingService()
