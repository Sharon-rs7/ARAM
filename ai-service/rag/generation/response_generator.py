import json
from typing import Dict, Any, List, Optional
from rag.schemas.rag_response import (
    RAGStructuredResponse,
    RAGRetrievalResult,
    RAGResultStatus,
    SourceType,
    LawCitation,
    PunishmentDetail,
    SourceReference,
    CategoryInfo,
    AuthorityProvenance,
    LegalClaim
)
from llm.llm_router import llm_router
from app.safety.emergency_engine import get_emergency_fallback_guidance

def _clean_template_text(raw: str) -> str:
    """Strips raw internal template labels like 'Sample Grievances:' before display."""
    if not raw:
        return ""
    cleaned = raw
    for marker in ("Sample Grievances:", "Sample Grievance:"):
        if marker in cleaned:
            cleaned = cleaned.split(marker, 1)[0].strip()
    return cleaned.strip()

def generate_rag_response(
    query: str,
    language: str,
    category_id: str,
    category_name: str,
    recommended_authority: str,
    required_documents: List[str],
    retrieval_result: RAGRetrievalResult,
    case_summary: str = ""
) -> RAGStructuredResponse:
    """
    Generates a structured, fully grounded legal-aid response by routing through
    the Multi-Provider LLM Router (Qwen -> Gemini -> Grounded Fallback)
    with strict Grounding Validation.
    """
    guided_data = llm_router.route_and_generate(
        query=query,
        retrieval_result=retrieval_result,
        language=language,
        category_name=category_name,
        recommended_authority=recommended_authority,
        required_documents=required_documents,
        case_summary=case_summary
    )

    # Strictly fail-closed whenever retrieval found no sufficient relevant statutory context
    is_fail_closed = (
        retrieval_result.status == RAGResultStatus.NO_RELEVANT_SOURCE or
        not retrieval_result.has_sufficient_context or
        not retrieval_result.top_k_chunks
    )

    valid_chunk_ids = {c.chunk_id: c for c in retrieval_result.top_k_chunks}
    has_verified_statute = any(c.source_type == SourceType.VERIFIED_OFFICIAL_STATUTE for c in retrieval_result.top_k_chunks)
    retrieval_mode = (retrieval_result.diagnostics or {}).get("retrievalMode", "unknown")

    # Format laws / references strictly preserving source classification
    laws: List[LawCitation] = []
    if not is_fail_closed:
        seen_laws = set()
        raw_sections = guided_data.get("sections", [])
        
        if not raw_sections and retrieval_result.top_k_chunks:
            for c in retrieval_result.top_k_chunks[:2]:
                if c.source_type == SourceType.VERIFIED_OFFICIAL_STATUTE:
                    rel_text = f"Retrieved statutory provision under {c.act_name}"
                    title_text = f"Section {c.section}" if c.section else "Statutory Provision"
                elif c.source_type == SourceType.OFFICIAL_GOVERNMENT_GUIDANCE:
                    rel_text = f"Official government guidance reference: {c.act_name}"
                    title_text = "Official Guidance"
                elif c.source_type == SourceType.GENERAL_INFORMATIONAL_TEMPLATE:
                    rel_text = f"General informational template (not a verified statutory citation): {c.act_name}"
                    title_text = "Informational Template"
                else:
                    rel_text = f"Unverified reference: {c.act_name} (confirm with a qualified legal professional)"
                    title_text = "Unverified Reference"
                raw_sections.append({
                    "act": c.act_name,
                    "section": c.section,
                    "title": title_text,
                    "relevance": rel_text,
                    "sourceType": c.source_type,
                })

        for s in raw_sections:
            act_name = s.get("act", "Legal-Aid Reference")
            sec_num = s.get("section")
            dedup_key = (act_name.strip().lower(), str(sec_num or "").strip())
            if dedup_key in seen_laws:
                continue
            seen_laws.add(dedup_key)

            matched_chunk_id = None
            matched_source_type = s.get("sourceType") or SourceType.UNVERIFIED_INFORMATION
            for cid, c in valid_chunk_ids.items():
                if c.act_name == act_name or (c.section and str(c.section) == str(sec_num)):
                    matched_chunk_id = cid
                    matched_source_type = c.source_type
                    break

            is_statute_verified = bool(matched_chunk_id) and matched_source_type == SourceType.VERIFIED_OFFICIAL_STATUTE
            raw_expl = _clean_template_text(str(s.get("relevance", "")))
            if not raw_expl:
                raw_expl = (
                    f"Retrieved statutory provision under {act_name}"
                    if is_statute_verified
                    else f"General legal-aid template reference for {act_name} (not a verified statutory citation)"
                )
            elif not is_statute_verified and "verified statutory provision" in raw_expl.lower():
                raw_expl = raw_expl.replace("Verified statutory provision", "General informational template (not a verified statutory citation)")

            laws.append(LawCitation(
                actName=act_name,
                section=sec_num,
                provision=s.get("title", raw_expl),
                explanation=raw_expl,
                sourceChunkId=matched_chunk_id,
                sourceType=matched_source_type,
                verified=is_statute_verified
            ))

    # Format punishment
    if is_fail_closed or not laws:
        punishment = PunishmentDetail(
            available=False,
            details="Punishment/penalty information was not found in the retrieved verified legal sources for this specific grievance.",
            sourceChunkId=None,
            verified=False
        )
    else:
        consequences = guided_data.get("possible_consequences", [])
        punish_details = "Punishment/penalty information was not found in the retrieved verified legal sources for this exact grievance."
        punish_available = False
        
        if consequences:
            first_cons = consequences[0]
            desc = first_cons.get("description", "")
            if any(w in desc.lower() for w in ["imprisonment", "fine", "penalty", "liable", "punishable"]):
                punish_details = desc
                punish_available = True

        punishment = PunishmentDetail(
            available=punish_available,
            details=punish_details,
            sourceChunkId=retrieval_result.top_k_chunks[0].chunk_id if (retrieval_result.top_k_chunks and punish_available) else None,
            verified=punish_available
        )

    # Format sources
    sources: List[SourceReference] = []
    if not is_fail_closed:
        seen_sources = set()
        for idx, c in enumerate(retrieval_result.top_k_chunks):
            s_key = (c.act_name, str(c.section))
            if s_key in seen_sources:
                continue
            seen_sources.add(s_key)
            score = retrieval_result.scores[idx] if idx < len(retrieval_result.scores) else 0.85
            sources.append(SourceReference(
                chunkId=c.chunk_id,
                actName=c.act_name,
                section=c.section,
                source=c.source,
                sourceType=c.source_type,
                relevanceScore=score
            ))

    understanding = guided_data.get("understanding", guided_data.get("problemUnderstanding", query))
    procedure_steps = guided_data.get("procedure", guided_data.get("nextSteps", []))
    if not procedure_steps:
        procedure_steps = [
            "Organize all relevant evidentiary documents and proofs.",
            f"Submit formal representation to {recommended_authority}.",
            "Track application status using official acknowledgement number."
        ]

    docs = required_documents if not is_fail_closed else []
    suggested_evidence = guided_data.get("suggestedEvidence", [
        "Relevant transaction records or receipts",
        "Chronological messages / communications",
        "Identity proof"
    ])

    provider_used = guided_data.get("provider", "rag_router")
    raw_reply = guided_data.get("reply")
    # Never echo raw template blobs ('Sample Grievances: ...') directly to the user
    if raw_reply and ("Sample Grievances:" in raw_reply or "Sample Grievance:" in raw_reply):
        raw_reply = None
    formatted_answer = raw_reply or _build_formatted_answer(
        understanding=understanding,
        laws=laws,
        punishment=punishment,
        authority=recommended_authority,
        docs=docs,
        steps=procedure_steps,
        suggested_evidence=suggested_evidence,
        is_fail_closed=is_fail_closed,
        has_verified_statute=has_verified_statute,
        language=language
    )

    is_sensitive = category_name in ["DOMESTIC_VIOLENCE", "WOMEN_SAFETY", "WOMEN_SAFETY_DOMESTIC_VIOLENCE", "CYBER_CRIME", "CRIMINAL_COMPLAINT", "CHILD_SAFETY"]
    is_emergency = category_name in ["DOMESTIC_VIOLENCE", "WOMEN_SAFETY", "WOMEN_SAFETY_DOMESTIC_VIOLENCE", "CHILD_SAFETY"]
    if is_emergency:
        em_fallback = get_emergency_fallback_guidance(category_name, language=language, text=query)
        if em_fallback["response"] not in formatted_answer:
            formatted_answer = em_fallback["response"] + "\n\n---\n\n" + formatted_answer

    human_review = is_sensitive or is_fail_closed or (not has_verified_statute) or guided_data.get("human_review_required", False)
    auth_verified = not is_fail_closed and has_verified_statute and bool(recommended_authority)
    rec_auth = recommended_authority if (not is_fail_closed and bool(recommended_authority)) else None
    auth_prov = AuthorityProvenance(
        authority=rec_auth,
        verified=auth_verified,
        sourceChunkId=retrieval_result.top_k_chunks[0].chunk_id if (rec_auth and retrieval_result.top_k_chunks) else None,
        routingNote=(
            "Matched verified statutory authority."
            if auth_verified
            else ("Suggested authority from general legal-aid template (please confirm)." if rec_auth else "Share a few more details so we can suggest the exact office.")
        )
    )

    claims = [
        LegalClaim(
            claim=l.explanation,
            sourceChunkId=l.sourceChunkId,
            sourceType=l.sourceType,
            act=l.actName,
            section=l.section,
            verified=l.verified
        )
        for l in laws
    ]

    return RAGStructuredResponse(
        language=language,
        problemUnderstanding=understanding,
        rag_status=retrieval_result.status,
        hasVerifiedStatute=has_verified_statute,
        retrievalMode=retrieval_mode,
        category=CategoryInfo(id=category_id, name=category_name),
        laws=laws,
        punishment=punishment,
        authorityProvenance=auth_prov,
        recommendedAuthority=rec_auth,
        authorityVerified=auth_verified,
        verifiedRequiredDocuments=docs if not is_fail_closed else [],
        suggestedEvidence=suggested_evidence,
        claims=claims,
        nextSteps=procedure_steps,
        humanReviewRequired=human_review,
        emergency=is_emergency,
        sources=sources,
        disclaimer="This information is for general legal-aid guidance and is not a substitute for advice from a qualified legal professional.",
        documents=docs,
        documents_required=docs,
        answer=formatted_answer,
        reply=formatted_answer,
        confidence=retrieval_result.highest_score if (not is_fail_closed and retrieval_result.highest_score > 0) else 0.50,
        suggestedActions=procedure_steps[:3] if procedure_steps else ["Submit complaint", "Connect with Legal Guide"],
        citations=guided_data.get("citations", [])
    )

def _build_formatted_answer(
    understanding: str,
    laws: List[LawCitation],
    punishment: PunishmentDetail,
    authority: str,
    docs: List[str],
    steps: List[str],
    suggested_evidence: List[str],
    is_fail_closed: bool,
    language: str,
    has_verified_statute: bool = False
) -> str:
    parts = []
    nl = "\n"
    
    if language in ("ta_tanglish", "ta-en", "ta_en", "tanglish"):
        if not is_fail_closed and laws:
            heading = (
                "### Sambandhappatta Sattangal & Pirivugal (Verified Source):"
                if has_verified_statute
                else "### Pothuvaana Satta Udhavi Vazhikaattudhal (Informational Template — Verified Statute Alla):"
            )
            parts.append(heading)
            for l in laws:
                sec_str = f" (Section {l.section})" if l.section else ""
                parts.append(f"• **{l.actName}{sec_str}**: {l.explanation}")
            parts.append(f"### Theervu / Legal Remedy:\n{punishment.details}")
            parts.append(f"### Yaarai Anuganum:\n• **{authority}**")
            if docs:
                parts.append(f"### Thevaiyaana Aavanangal (Documents):\n• " + f"{nl}• ".join(docs))
        else:
            parts.append(f"### Adutha Katta Vazhikaattudhal:\n{understanding}")
            if suggested_evidence:
                parts.append(f"### Kaiyil Vaithirukka Vendiyavai:\n• " + f"{nl}• ".join(suggested_evidence))
        if steps:
            parts.append(f"### Adutha Katta Nadavadikkaigal:\n" + nl.join(f"{i+1}. {s}" for i, s in enumerate(steps)))
    elif language == "ta":
        if not is_fail_closed and laws:
            heading = (
                "### தொடர்புடைய சட்டங்கள் & பிரிவுகள் (சரிபார்க்கப்பட்ட மூலம்):"
                if has_verified_statute
                else "### பொதுவான சட்ட உதவி வழிகாட்டுதல் (மாதிரி தகவல் — சரிபார்க்கப்பட்ட சட்டப் பிரிவு அல்ல):"
            )
            parts.append(heading)
            for l in laws:
                sec_str = f" - பிரிவு {l.section}" if l.section else ""
                parts.append(f"• **{l.actName}{sec_str}**: {l.explanation}")
            parts.append(f"### தீர்வு / அபராதம் விபரம்:\n{punishment.details}")
            parts.append(f"### யாரை அணுக வேண்டும்:\n• **{authority}**")
            if docs:
                parts.append(f"### தேவையான ஆவணங்கள்:\n• " + f"{nl}• ".join(docs))
        else:
            parts.append(f"### அடுத்த கட்ட வழிகாட்டுதல்:\n{understanding}")
            if suggested_evidence:
                parts.append(f"### கையில் வைத்திருக்க வேண்டியவை:\n• " + f"{nl}• ".join(suggested_evidence))
        if steps:
            parts.append(f"### அடுத்த கட்ட நடவடிக்கைகள்:\n" + nl.join(f"{i+1}. {s}" for i, s in enumerate(steps)))
    elif language == "hi":
        if not is_fail_closed and laws:
            heading = (
                "### प्रासंगिक अधिनियम और धाराएं (सत्यापित स्रोत):"
                if has_verified_statute
                else "### सामान्य कानूनी सहायता मार्गदर्शन (टेम्प्लेट जानकारी — सत्यापित कानूनी धारा नहीं):"
            )
            parts.append(heading)
            for l in laws:
                sec_str = f" - धारा {l.section}" if l.section else ""
                parts.append(f"• **{l.actName}{sec_str}**: {l.explanation}")
            parts.append(f"### समाधान / जुर्माना विवरण:\n{punishment.details}")
            parts.append(f"### कहाँ शिकायत करें:\n• **{authority}**")
            if docs:
                parts.append(f"### आवश्यक दस्तावेज:\n• " + f"{nl}• ".join(docs))
        else:
            parts.append(f"### व्यावहारिक मार्गदर्शन:\n{understanding}")
            if suggested_evidence:
                parts.append(f"### संभालकर रखने योग्य जानकारी:\n• " + f"{nl}• ".join(suggested_evidence))
        if steps:
            parts.append(f"### अगले कदम:\n" + nl.join(f"{i+1}. {s}" for i, s in enumerate(steps)))
    else:
        if not is_fail_closed and laws:
            heading = (
                "### Relevant Laws & Sections (Verified Statutory Source):"
                if has_verified_statute
                else "### General Legal-Aid Guidance (Informational Template — Not a Verified Statutory Citation):"
            )
            parts.append(heading)
            for l in laws:
                sec_str = f" (Section {l.section})" if l.section else ""
                parts.append(f"• **{l.actName}{sec_str}**: {l.explanation}")
            parts.append(f"### Possible Legal Remedy:\n{punishment.details}")
            parts.append(f"### Where to Approach:\n• **{authority}**")
            if docs:
                parts.append(f"### Documents to Keep Ready:\n• " + f"{nl}• ".join(docs))
        else:
            parts.append(f"### Practical Guidance:\n{understanding}")
            if suggested_evidence:
                parts.append(f"### Helpful Details to Gather:\n• " + f"{nl}• ".join(suggested_evidence))
        if steps:
            parts.append(f"### Recommended Next Steps:\n" + nl.join(f"{i+1}. {s}" for i, s in enumerate(steps)))

    return "\n\n".join(parts)
