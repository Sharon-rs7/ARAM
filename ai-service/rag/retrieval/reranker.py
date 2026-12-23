from typing import List, Dict, Any, Tuple
from rag.retrieval.jurisdiction_filter import get_chunk_state, get_act_domain

class LegalRelevanceReranker:
    @staticmethod
    def calculate_rerank_score(
        chunk: Dict[str, Any],
        dense_score: float,
        bm25_score: float,
        category: str,
        user_state: str = "Tamil Nadu",
        dense_available: bool = True
    ) -> float:
        title = str(chunk.get("title") or chunk.get("act_name") or "")
        jurisdiction = str(chunk.get("jurisdiction") or "")
        
        chunk_state = get_chunk_state(jurisdiction, title)
        act_domain = get_act_domain(title)

        norm_dense = max(0.0, min(1.0, dense_score))
        # Fail closed when no actual dense or lexical signal matched
        if (not dense_available or norm_dense <= 0.0) and bm25_score <= 0.0:
            return 0.0

        # Use smooth non-saturating BM25 normalization so stronger lexical matches stay strictly ahead
        if dense_available and norm_dense > 0.0:
            norm_bm25 = bm25_score / (bm25_score + 12.0) if bm25_score > 0.0 else 0.0
            base_score = (norm_dense * 0.60) + (norm_bm25 * 0.40)
        else:
            norm_bm25 = bm25_score / (bm25_score + 8.0)
            base_score = norm_bm25 * 0.80

        jur_bonus = 0.0
        if chunk_state.lower() == user_state.lower():
            jur_bonus = 0.08
        elif chunk_state == "Central":
            jur_bonus = 0.05
        else:
            jur_bonus = -0.30

        domain_bonus = 0.0
        if category in ["PROPERTY_DISPUTE", "PROPERTY_CIVIL_DISPUTE"] and act_domain in ["PROPERTY_DISPUTE", "TENANCY_DISPUTE", "PROPERTY_MUNICIPAL"]:
            domain_bonus = 0.12
        elif category in ["TENANCY_DISPUTE", "RENT_TENANT_DISPUTE"] and act_domain in ["TENANCY_DISPUTE", "PROPERTY_DISPUTE"]:
            domain_bonus = 0.12
        elif category == "LABOUR_DISPUTE" and act_domain in ["LABOUR_DISPUTE", "PENSION_BENEFITS", "MARITIME_SHIPPING"]:
            domain_bonus = 0.12
        elif category == "CONSUMER_COMPLAINT" and act_domain in ["CONSUMER_COMPLAINT", "CIVIC_MUNICIPAL", "PUBLIC_HEALTH"]:
            domain_bonus = 0.12
        elif category in ["TAX_DISPUTE", "TAX_GST", "TAX_CESS"] and act_domain in ["TAX_GST", "TAX_CESS", "AGRICULTURE_TAX"]:
            domain_bonus = 0.12
        elif category in ["COOPERATIVE", "COOPERATIVE_DISPUTE"] and act_domain in ["COOPERATIVE", "ADMINISTRATIVE"]:
            domain_bonus = 0.12
        elif category in ["ADMINISTRATIVE", "ADMINISTRATIVE_DISPUTE", "CORRUPTION_BRIBERY"] and act_domain in ["ADMINISTRATIVE", "CORRUPTION_LOKAYUKTA"]:
            domain_bonus = 0.12
        elif category in ["STATE_SECURITY", "CRIMINAL_COMPLAINT"] and act_domain in ["STATE_SECURITY", "CRIMINAL_COMPLAINT"]:
            domain_bonus = 0.12
        elif category in ["PROPERTY_MUNICIPAL", "CIVIC_MUNICIPAL", "CIVIC_INFRASTRUCTURE"] and act_domain in ["PROPERTY_MUNICIPAL", "CIVIC_MUNICIPAL"]:
            domain_bonus = 0.12
        elif category in ["WOMEN_SAFETY_DOMESTIC_VIOLENCE", "DOMESTIC_VIOLENCE"] and act_domain in ["WOMEN_SAFETY_DOMESTIC_VIOLENCE", "GENERAL_LEGAL_AID"]:
            domain_bonus = 0.12
        elif category == "EDUCATION_DISPUTE" and act_domain in ["EDUCATION", "ADMINISTRATIVE"]:
            domain_bonus = 0.12
        elif category in ["MARITIME_DISPUTE", "SPORTS_DISPUTE", "AGRICULTURE_DISPUTE"] and act_domain in ["MARITIME_SHIPPING", "SPORTS_ANTI_DOPING", "AGRICULTURE", "AGRICULTURE_TAX"]:
            domain_bonus = 0.12
        elif category == "GENERAL_LEGAL_AID" and act_domain == "GENERAL_LEGAL_AID":
            domain_bonus = 0.12
        elif category == "GENERAL_LEGAL_AID" and act_domain != "GENERAL_STATUTE":
            domain_bonus = 0.06
        elif act_domain == "GENERAL_LEGAL_AID":
            domain_bonus = 0.04

        auth_text = (str(chunk.get("authority", "")) + " " + str(chunk.get("source", ""))).lower()
        auth_bonus = 0.0
        if any(w in auth_text for w in ["gazette", "legislation", "parliament", "assembly", "high court", "supreme court"]):
            auth_bonus = 0.04
        elif any(w in auth_text for w in ["dlsa", "nalsa", "tlsc"]):
            auth_bonus = 0.03

        total_bonus = jur_bonus + domain_bonus + auth_bonus
        if total_bonus > 0:
            total_bonus *= (0.30 + 0.70 * min(1.0, base_score * 1.4))

        final_score = base_score + total_bonus
        return round(max(0.0, min(1.0, final_score)), 4)

    @classmethod
    def rerank_candidates(
        cls,
        candidates: List[Tuple[int, Dict[str, Any], float, float]],
        category: str,
        user_state: str = "Tamil Nadu",
        dense_available: bool = True
    ) -> List[Tuple[Dict[str, Any], float]]:
        scored = []
        for idx, chunk, d_score, b_score in candidates:
            r_score = cls.calculate_rerank_score(
                chunk, d_score, b_score, category, user_state, dense_available=dense_available
            )
            scored.append((chunk, r_score))
            
        scored.sort(key=lambda x: x[1], reverse=True)
        return scored

legal_reranker = LegalRelevanceReranker()
