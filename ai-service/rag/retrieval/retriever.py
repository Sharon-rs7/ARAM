import os
import re
import joblib
import numpy as np
from typing import List, Tuple, Dict, Any, Optional, Set

from rag.config import rag_config
from rag.schemas.rag_response import LegalChunkProvenance, RAGRetrievalResult, RAGResultStatus, SourceType, classify_source_type
from rag.retrieval.bm25_indexer import bm25_indexer, extract_substantive_tokens
from rag.retrieval.jurisdiction_filter import detect_jurisdiction_from_text, get_chunk_state
from rag.retrieval.legal_gate import legal_gate
from rag.retrieval.reranker import legal_reranker
from rag.retrieval.query_analyzer import query_analyzer
from app.services.embedding_service import embedding_service
from app.nlp.language_detector import language_detector

class LegalRetriever:
    """
    Hybrid Multi-Representation Legal Retriever with Reciprocal Rank Fusion (RRF),
    multi-domain routing, fact-aware reranking, and fail-closed legal gating.
    """

    def __init__(self):
        self.index = None
        self._load_index()

    def _load_index(self):
        path = rag_config.vector_store_path
        if os.path.exists(path):
            try:
                self.index = joblib.load(path)
                chunks = self.index.get("chunks", [])
                bm25_indexer.build_index(chunks)
                print(f"[RAG HYBRID RETRIEVER] Loaded vector & BM25 indices with {len(chunks)} chunks from {path}")
            except Exception as e:
                print(f"[RAG RETRIEVER ERROR] Failed loading index {path}: {e}")
                self.index = None
        else:
            print(f"[RAG RETRIEVER WARNING] Vector index not found at {path}")
            self.index = None

    def is_ready(self) -> bool:
        return self.index is not None and "embeddings" in self.index and "chunks" in self.index and bm25_indexer.is_indexed

    def has_nonzero_embeddings(self) -> bool:
        if not self.index or "embeddings" not in self.index:
            return False
        try:
            emb = self.index["embeddings"]
            return bool(np.any(emb))
        except Exception:
            return False

    def get_retrieval_mode(self) -> str:
        if not self.is_ready():
            return "unavailable"
        if embedding_service.is_model_loaded() and self.has_nonzero_embeddings():
            return "hybrid_dense_bm25"
        if bm25_indexer.is_indexed:
            return "bm25_lexical_fallback"
        return "unavailable"

    def get_index_stats(self) -> Dict[str, Any]:
        chunks = (self.index or {}).get("chunks", [])
        doc_ids = {str(c.get("document_id") or c.get("doc_id") or c.get("chunk_id") or idx) for idx, c in enumerate(chunks)}
        breakdown = {st.value: 0 for st in SourceType}
        for c in chunks:
            breakdown[classify_source_type(c).value] += 1
        emb = (self.index or {}).get("embeddings")
        emb_dim = int(emb.shape[1]) if (emb is not None and hasattr(emb, "shape") and len(emb.shape) == 2) else 0
        return {
            "loadedDocumentCount": len(doc_ids),
            "indexedChunkCount": len(chunks),
            "embeddingDimension": emb_dim,
            "hasNonZeroEmbeddings": self.has_nonzero_embeddings(),
            "retrievalMode": self.get_retrieval_mode(),
            "sourceBreakdown": breakdown,
        }

    def retrieve(
        self,
        query: str,
        category: str = "GENERAL_LEGAL_AID",
        user_state: str = "Tamil Nadu",
        top_k: Optional[int] = None,
        threshold: Optional[float] = None,
        language_override: Optional[str] = None,
        history_summary: str = ""
    ) -> RAGRetrievalResult:
        if not query or not query.strip():
            return RAGRetrievalResult(
                query="",
                detected_language="en",
                retrieval_query="",
                top_k_chunks=[],
                scores=[],
                highest_score=0.0,
                grounded_context="",
                has_sufficient_context=False,
                status=RAGResultStatus.NO_RELEVANT_SOURCE
            )

        k = top_k or rag_config.top_k
        thresh = threshold if threshold is not None else rag_config.similarity_threshold

        if language_override:
            det_lang = language_override
        else:
            lang_det = language_detector.detect(query)
            det_lang = lang_det.get("language", "en")

        # 1. Dynamic NLP Multi-Representation Query Analysis
        analysis = query_analyzer.analyze(
            raw_query=query,
            category=category,
            user_state=user_state,
            history_summary=history_summary
        )

        resolved_state = analysis["jurisdiction"]["state"]
        detected_domains = analysis["detectedDomains"]
        if category not in detected_domains and category != "GENERAL_LEGAL_AID":
            detected_domains.insert(0, category)

        if not self.is_ready():
            self._load_index()
            if not self.is_ready():
                return RAGRetrievalResult(
                    query=query,
                    detected_language=det_lang,
                    retrieval_query=analysis["jurisdictionAwareQuery"],
                    top_k_chunks=[],
                    scores=[],
                    highest_score=0.0,
                    grounded_context="",
                    has_sufficient_context=False,
                    status=RAGResultStatus.NO_RELEVANT_SOURCE
                )

        chunks = self.index["chunks"]
        embeddings = self.index["embeddings"]

        # 2. Multi-Representation Hybrid Search with Reciprocal Rank Fusion (RRF)
        core_queries = list(dict.fromkeys([
            q for q in [
                analysis["originalQuery"],
                analysis["normalizedQuery"],
                analysis["legalConceptQuery"],
            ] if q and len(q.strip()) > 1
        ]))
        query_variants = list(dict.fromkeys(
            core_queries + [
                q for q in [
                    analysis["keywordQuery"],
                    analysis["jurisdictionAwareQuery"]
                ] if q and len(q.strip()) > 1
            ]
        ))

        rrf_scores: Dict[int, float] = {}
        dense_scores_map: Dict[int, float] = {}
        bm25_scores_map: Dict[int, float] = {}
        core_bm25_scores_map: Dict[int, float] = {}
        rrf_k = 60.0
        dense_available = embedding_service.is_model_loaded() and bool(np.any(embeddings))

        for q_text in query_variants:
            is_core_query = q_text in core_queries
            # A. Dense Embedding Search
            if dense_available:
                q_emb = embedding_service.encode([q_text])
                if q_emb.shape[0] > 0:
                    sims = np.dot(embeddings, q_emb[0])
                    top_dense_indices = np.argsort(sims)[::-1][:40]
                    for rank, idx in enumerate(top_dense_indices):
                        sim_val = float(sims[idx])
                        dense_scores_map[idx] = max(dense_scores_map.get(idx, 0.0), sim_val)
                        rrf_scores[idx] = rrf_scores.get(idx, 0.0) + (1.0 / (rrf_k + rank + 1))

            # B. BM25 Search
            bm25_res = bm25_indexer.search(q_text, top_k=40)
            for rank, (idx, bm_val) in enumerate(bm25_res):
                bm25_scores_map[idx] = max(bm25_scores_map.get(idx, 0.0), bm_val)
                if is_core_query:
                    core_bm25_scores_map[idx] = max(core_bm25_scores_map.get(idx, 0.0), bm_val)
                rrf_scores[idx] = rrf_scores.get(idx, 0.0) + (1.0 / (rrf_k + rank + 1))

        # 2.5 Named-Act Grounding Guard: reject queries referencing specific unknown/fictional Acts
        named_act_tokens = self._extract_named_act_tokens(query)
        if named_act_tokens:
            # Verify at least one chunk in the corpus matches all/most distinctive tokens of the named Act
            named_act_supported = False
            for idx in rrf_scores.keys():
                matched_n, cov_n = bm25_indexer.get_term_coverage(named_act_tokens, idx)
                if matched_n >= max(1, len(named_act_tokens) - 1) and cov_n >= 0.5:
                    named_act_supported = True
                    break
            if not named_act_supported:
                return RAGRetrievalResult(
                    query=query,
                    detected_language=det_lang,
                    retrieval_query=analysis["jurisdictionAwareQuery"],
                    top_k_chunks=[],
                    scores=[],
                    highest_score=0.0,
                    grounded_context="",
                    has_sufficient_context=False,
                    status=RAGResultStatus.NO_RELEVANT_SOURCE,
                    diagnostics={
                        "originalQuery": analysis["originalQuery"],
                        "reason": "Named Act not found in local legal corpus",
                        "namedActTokens": named_act_tokens,
                        "status": RAGResultStatus.NO_RELEVANT_SOURCE.value
                    }
                )

        # 3. Multi-Domain Legal Gating & Candidate Evaluation
        all_candidate_indices = sorted(rrf_scores.keys(), key=lambda i: rrf_scores[i], reverse=True)[:80]
        gated_candidates = []
        rejected_debug = []

        # Build substantive tokens for lexical coverage gating when dense embeddings are unavailable
        orig_substantive = extract_substantive_tokens(query)
        concept_substantive = extract_substantive_tokens(analysis["legalConceptQuery"]) if analysis.get("concepts") else []
        coverage_tokens = concept_substantive if concept_substantive else orig_substantive

        for idx in all_candidate_indices:
            raw_c = chunks[idx]
            d_s = dense_scores_map.get(idx, 0.0)
            b_s = core_bm25_scores_map.get(idx, 0.0) if not dense_available else bm25_scores_map.get(idx, 0.0)

            # In lexical-only mode, reject chunks with zero match against actual query/concept tokens
            if not dense_available and b_s <= 0.0:
                rejected_debug.append((idx, raw_c.get("title", ""), "Rejected: zero core lexical match"))
                continue

            passed_gate = False
            best_reason = "Rejected across all domains"

            # Check gating against all detected domains
            for dom in detected_domains:
                is_valid, reason = legal_gate.validate_chunk(
                    chunk=raw_c,
                    category=dom,
                    user_state=resolved_state,
                    user_intent=analysis["intents"][0] if analysis["intents"] else "GENERAL_GRIEVANCE",
                    query_text=analysis["jurisdictionAwareQuery"]
                )
                if is_valid:
                    passed_gate = True
                    best_reason = reason
                    break
                else:
                    best_reason = reason

            if passed_gate:
                gated_candidates.append((idx, raw_c, d_s, b_s))
            else:
                rejected_debug.append((idx, raw_c.get("title", ""), best_reason))

        # 4. Fact-Aware Reranking
        reranked_results = legal_reranker.rerank_candidates(
            candidates=gated_candidates,
            category=category,
            user_state=resolved_state,
            dense_available=dense_available
        )

        # 4.5 Lexical Coverage Guard (prevents single generic word match from citing irrelevant chunks)
        if not dense_available and reranked_results and coverage_tokens and not analysis.get("concepts"):
            top_chunk = reranked_results[0][0]
            top_idx = next((idx for idx, c, _, _ in gated_candidates if c is top_chunk), -1)
            matched_cnt, cov_ratio = bm25_indexer.get_term_coverage(coverage_tokens, top_idx)
            if len(coverage_tokens) >= 3 and cov_ratio < 0.34:
                reranked_results = []
            elif matched_cnt == 0:
                reranked_results = []

        # 5. Score Threshold Filtering
        valid_reranked = [r for r in reranked_results if r[1] >= max(0.35, thresh - 0.10)]

        matched_chunks: List[LegalChunkProvenance] = []
        matched_scores: List[float] = []
        context_blocks: List[str] = []

        for raw_c, final_score in valid_reranked[:k]:
            s_type = classify_source_type(raw_c)
            raw_source = str(raw_c.get("source", "Unverified Source"))
            if s_type == SourceType.GENERAL_INFORMATIONAL_TEMPLATE and "kanoongpt" in raw_source.lower():
                raw_source = "ARAM Legal Problem Templates (legal_problem_templates.json)"
            chunk_obj = LegalChunkProvenance(
                chunk_id=str(raw_c.get("chunk_id", "chk_unknown")),
                document_id=str(raw_c.get("doc_id", raw_c.get("document_id", "doc_unknown"))),
                source=raw_source,
                act_name=str(raw_c.get("act_name", raw_c.get("title", "Indian Legal Aid Reference"))),
                chapter=raw_c.get("chapter"),
                section=str(raw_c.get("section", "")) if raw_c.get("section") else None,
                subsection=raw_c.get("subsection"),
                jurisdiction=str(raw_c.get("jurisdiction", resolved_state)),
                language=str(raw_c.get("language", "en")),
                text=str(raw_c.get("text", "")),
                source_type=s_type,
                metadata=raw_c.get("metadata", {"source_type": s_type.value, "country": "India"})
            )

            matched_chunks.append(chunk_obj)
            matched_scores.append(final_score)

            sec_info = f"Section {chunk_obj.section}" if chunk_obj.section else "General Provision / Template"
            context_blocks.append(
                f"[Source Chunk ID: {chunk_obj.chunk_id}]\n"
                f"Source Type: {s_type.value}\n"
                f"Source: {chunk_obj.source}\n"
                f"Title / Act: {chunk_obj.act_name}\n"
                f"{sec_info}\n"
                f"Jurisdiction: {chunk_obj.jurisdiction}\n"
                f"Text:\n{chunk_obj.text}"
            )

        highest_score = matched_scores[0] if matched_scores else 0.0
        has_sufficient = len(matched_chunks) > 0 and highest_score >= thresh
        grounded_context = "\n\n---\n\n".join(context_blocks) if has_sufficient else ""
        
        if not has_sufficient:
            matched_chunks = []
            matched_scores = []
            status = RAGResultStatus.NO_RELEVANT_SOURCE
        elif any(c.source_type == SourceType.VERIFIED_OFFICIAL_STATUTE for c in matched_chunks):
            status = RAGResultStatus.VERIFIED
        else:
            status = RAGResultStatus.PARTIALLY_VERIFIED

        diagnostics_data = {
            "originalQuery": analysis["originalQuery"],
            "normalizedQuery": analysis["normalizedQuery"],
            "legalConceptQuery": analysis["legalConceptQuery"],
            "detectedDomains": detected_domains,
            "jurisdiction": analysis["jurisdiction"],
            "retrievalMode": self.get_retrieval_mode(),
            "denseAvailable": dense_available,
            "totalCandidatesRetrieved": len(all_candidate_indices),
            "gatedCandidatesCount": len(gated_candidates),
            "rerankedCount": len(valid_reranked),
            "rejectedCount": len(rejected_debug),
            "sourceTypes": [c.source_type.value for c in matched_chunks],
            "status": status.value
        }

        return RAGRetrievalResult(
            query=query,
            detected_language=det_lang,
            retrieval_query=analysis["jurisdictionAwareQuery"],
            top_k_chunks=matched_chunks,
            scores=matched_scores,
            highest_score=round(highest_score, 4),
            grounded_context=grounded_context,
            has_sufficient_context=has_sufficient,
            status=status,
            diagnostics=diagnostics_data
        )

    @staticmethod
    def _extract_named_act_tokens(query: str) -> List[str]:
        """
        Extracts distinctive name/year tokens when a query cites a specific named Act
        (e.g., 'Mars Spaceship Act 2099') so unknown or fictional Acts fail closed.
        """
        if not query:
            return []
        ignored = {
            "the", "this", "that", "under", "what", "which", "with", "from", "into",
            "indian", "india", "tamil", "nadu", "state", "central", "fictional",
            "hypothetical", "imaginary", "fake", "new", "old", "amended", "act",
            "acts", "section", "penalty", "rule", "rules"
        }
        matches = re.findall(r"\b((?:[A-Z][A-Za-z0-9\-]+\s+){1,4})Act(?:\s+(\d{4}))?\b", query)
        tokens: List[str] = []
        for name_part, year in matches:
            for w in re.findall(r"[A-Za-z0-9\-]{2,}", name_part.lower()):
                if w not in ignored and w not in tokens:
                    tokens.append(w)
            if year and year not in tokens:
                tokens.append(year)
        return tokens

    def diagnose_retrieval(
        self,
        query: str,
        category: str = "GENERAL_LEGAL_AID",
        user_state: str = "Tamil Nadu"
    ) -> Dict[str, Any]:
        """
        Diagnostic telemetry method for inspecting RAG multi-stage pipeline.
        """
        res = self.retrieve(query=query, category=category, user_state=user_state)
        diag = res.diagnostics or {}
        diag["finalVerifiedSources"] = [
            {
                "chunkId": c.chunk_id,
                "actName": c.act_name,
                "section": c.section,
                "jurisdiction": c.jurisdiction,
                "score": res.scores[i] if i < len(res.scores) else 0.0
            }
            for i, c in enumerate(res.top_k_chunks)
        ]
        return diag

legal_retriever = LegalRetriever()
