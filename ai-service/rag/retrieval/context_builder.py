from typing import Dict, Any, List
from rag.schemas.rag_response import RAGRetrievalResult, LegalChunkProvenance, SourceType

def build_grounded_context(
    retrieval_result: RAGRetrievalResult,
    case_summary: str = "",
    max_chunks: int = 5
) -> str:
    """
    Constructs an explicit, source-classified context block for LLM synthesis.
    Distinguishes verified official statutes from general informational templates.
    """
    blocks = []
    
    if case_summary:
        blocks.append(f"### CITIZEN CASE CONTEXT ###\n{case_summary}")

    has_statute = any(c.source_type == SourceType.VERIFIED_OFFICIAL_STATUTE for c in retrieval_result.top_k_chunks)
    header = (
        "### RETRIEVED LEGAL SOURCES (INCLUDES VERIFIED STATUTES) ###"
        if has_statute
        else "### RETRIEVED GENERAL INFORMATIONAL TEMPLATES (NOT VERIFIED STATUTORY PROVISIONS) ###"
    )
    blocks.append(header)
    
    if not retrieval_result.top_k_chunks:
        blocks.append("NO RELEVANT SOURCE FOUND FOR THIS QUERY.")
    else:
        for idx, chunk in enumerate(retrieval_result.top_k_chunks[:max_chunks]):
            score = retrieval_result.scores[idx] if idx < len(retrieval_result.scores) else 0.0
            sec_str = f"Section: {chunk.section}" if chunk.section else "Section: Not specified"
            blocks.append(
                f"[Source Chunk #{idx + 1}]\n"
                f"Chunk ID: {chunk.chunk_id}\n"
                f"Source Type: {chunk.source_type.value}\n"
                f"Title / Act Name: {chunk.act_name}\n"
                f"{sec_str}\n"
                f"Relevance Score: {score}\n"
                f"Source Text:\n{chunk.text.strip()}"
            )
            
    return "\n\n".join(blocks)

build_rag_context_block = build_grounded_context


