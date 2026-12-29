import os
import time
from typing import Dict, Any, List, Optional
from llm.qwen_provider import qwen_provider
from llm.gemini_provider import gemini_provider
from llm.response_validator import grounding_validator, ValidationResult
from rag.schemas.rag_response import RAGRetrievalResult, LegalChunkProvenance

DOMAIN_LEGAL_KNOWLEDGE = {}

class LLMRouter:
    def __init__(self):
        self.primary_name = os.environ.get("LLM_PROVIDER_PRIMARY", "gemini").lower()
        self.fallback_name = os.environ.get("LLM_PROVIDER_FALLBACK", "gemini").lower()

    def get_provider(self, name: str):
        if name == "gemini":
            return gemini_provider
        elif name == "qwen":
            return qwen_provider
        return gemini_provider

    def generate_conversational_response(
        self,
        user_message: str,
        language: str = "en",
        conversation_history: Optional[List[Dict[str, str]]] = None,
        context_notes: Optional[str] = None
    ) -> str:
        return gemini_provider.generate_conversational_response(
            user_message=user_message,
            language=language,
            conversation_history=conversation_history,
            context_notes=context_notes
        )

    def route_and_generate(
        self,
        query: str,
        retrieval_result: RAGRetrievalResult,
        language: str,
        category_name: str,
        recommended_authority: str,
        required_documents: List[str],
        case_summary: Optional[str] = None
    ) -> Dict[str, Any]:
        start_time = time.time()
        retrieved_context = retrieval_result.grounded_context if retrieval_result else ""
        chunks = retrieval_result.top_k_chunks if retrieval_result else []

        provider_used = "none"
        fallback_used = False
        validation_res = None
        final_output = None

        # 1. Try Primary Provider (Qwen)
        primary_provider = self.get_provider(self.primary_name)
        if primary_provider and primary_provider.is_available():
            try:
                raw_res = primary_provider.generate_guidance(
                    query=query,
                    retrieved_context=retrieved_context,
                    language=language,
                    category_name=category_name,
                    recommended_authority=recommended_authority,
                    required_documents=required_documents,
                    case_summary=case_summary,
                    is_retry=False
                )
                val = grounding_validator.validate(raw_res, chunks, retrieved_context)
                if val.is_valid:
                    final_output = val.cleaned_response
                    provider_used = self.primary_name
                    validation_res = val
            except Exception as e:
                print(f"[LLM ROUTER] Primary provider failed: {e}")

        # 2. Try Fallback Provider (Gemini)
        if final_output is None:
            fallback_provider = self.get_provider(self.fallback_name)
            if fallback_provider and fallback_provider.is_available():
                try:
                    fallback_used = True
                    raw_res = fallback_provider.generate_guidance(
                        query=query,
                        retrieved_context=retrieved_context,
                        language=language,
                        category_name=category_name,
                        recommended_authority=recommended_authority,
                        required_documents=required_documents,
                        case_summary=case_summary,
                        is_retry=False
                    )
                    val = grounding_validator.validate(raw_res, chunks, retrieved_context)
                    if val.is_valid or val.grounded_score >= 0.7:
                        final_output = val.cleaned_response
                        provider_used = self.fallback_name
                        validation_res = val
                except Exception as e:
                    print(f"[LLM ROUTER] Fallback provider failed: {e}")

        # 3. Grounded Deterministic Chunk-Based Fallback
        if final_output is None:
            provider_used = "deterministic_rag" if chunks else "fail_closed_guard"
            fallback_used = True
            final_output = self._build_deterministic_fallback(
                query=query,
                retrieval_result=retrieval_result,
                language=language,
                category_name=category_name,
                recommended_authority=recommended_authority,
                required_documents=required_documents,
                case_summary=case_summary
            )
            validation_res = ValidationResult(bool(chunks), [], final_output, 1.0 if chunks else 0.0)

        latency = round(time.time() - start_time, 3)
        final_output["provider"] = provider_used
        final_output["fallback_used"] = fallback_used
        final_output["latency_seconds"] = latency
        final_output["grounded"] = validation_res.is_valid if validation_res else True
        final_output["grounding_score"] = validation_res.grounded_score if validation_res else 1.0

        if "citations" not in final_output or not final_output["citations"]:
            final_output["citations"] = [
                {
                    "documentTitle": c.act_name,
                    "section": c.section,
                    "sourceChunkId": c.chunk_id,
                    "relevanceScore": retrieval_result.scores[i] if i < len(retrieval_result.scores) else 0.85
                }
                for i, c in enumerate(chunks)
            ]

        return final_output

    def _detect_reply_style(self, query: str, language: str) -> str:
        """
        Determines natural reply style matching what the user actually wrote:
        - 'ta_en': mixed Tamil script + English words
        - 'ta_tanglish': Tamil written in English letters
        - 'ta': mostly pure Tamil script
        - 'hi': Hindi / Devanagari
        - 'en': English
        """
        q = query or ""
        lang = (language or "en").lower()
        if lang == "ta_en":
            return "ta_en"
        if lang == "ta_tanglish":
            return "ta_tanglish"
        if lang.startswith("hi"):
            return "hi"

        tamil_chars = sum(1 for ch in q if '\u0B80' <= ch <= '\u0BFF')
        latin_words = [w for w in __import__("re").findall(r"[A-Za-z]+", q) if len(w) >= 2]
        if tamil_chars > 0 and len(latin_words) >= 3:
            return "ta_en"
        if tamil_chars > 0:
            return "ta"
        if any('\u0900' <= ch <= '\u097F' for ch in q):
            return "hi"
        return "en"

    def _extract_location(self, query: str) -> Optional[str]:
        import re
        q = (query or "").lower()
        places = [
            ("nagapattinam", "Nagapattinam"), ("நாகப்பட்டின", "Nagapattinam (நாகப்பட்டினம்)"),
            ("chennai", "Chennai"), ("சென்னை", "Chennai (சென்னை)"),
            ("coimbatore", "Coimbatore"), ("கோயம்புத்தூர்", "Coimbatore (கோயம்புத்தூர்)"), ("கோவை", "Coimbatore (கோவை)"),
            ("madurai", "Madurai"), ("மதுரை", "Madurai (மதுரை)"),
            ("trichy", "Trichy"), ("tiruchirappalli", "Tiruchirappalli"), ("திருச்சி", "Trichy (திருச்சி)"),
            ("salem", "Salem"), ("சேலம்", "Salem (சேலம்)"),
            ("tirunelveli", "Tirunelveli"), ("திருநெல்வேலி", "Tirunelveli (திருநெல்வேலி)"),
            ("erode", "Erode"), ("ஈரோடு", "Erode (ஈரோடு)"),
            ("vellore", "Vellore"), ("வேலூர்", "Vellore (வேலூர்)"),
            ("thanjavur", "Thanjavur"), ("தஞ்சாவூர்", "Thanjavur (தஞ்சாவூர்)"),
            ("kanyakumari", "Kanyakumari"), ("கன்னியாகுமரி", "Kanyakumari (கன்னியாகுமரி)"),
            ("tuticorin", "Thoothukudi"), ("thoothukudi", "Thoothukudi"), ("தூத்துக்குடி", "Thoothukudi"),
        ]
        for key, label in places:
            if key in q:
                return label
        return None

    def _build_scenario_guidance(self, query: str, style: str, location: Optional[str]) -> Optional[Dict[str, Any]]:
        q = (query or "").lower()
        loc_en = f" in **{location}**" if location else " near you"
        loc_ta = f" **{location}** பகுதியில் உள்ள" if location else " அருகில் உள்ள"
        loc_plain = f" ({location})" if location else ""

        # Scenario 1: Lost wallet / purse / bag / passport / travel loss
        lost_words = ["lost", "missing", "misplaced", "wallet", "purse", "money bag", "bag lost",
                      "பணப்பை", "பர்ஸ்", "காணவில்லை", "தொலைந்து", "தொலைந்தது", "தொலைச்சிட்டேன்",
                      "miss aagiduchu", "tholanchiduchu", "tholainthathu", "panappai", "passport"]
        is_travel = any(w in q for w in ["travel", "travelling", "traveling", "flight", "train", "bus", "trip",
                                          "பயணம்", "சீனா", "china", "abroad", "foreign", "airport", "embassy", "visa"])
        is_lost = any(w in q for w in lost_words) and (
            any(w in q for w in ["wallet", "purse", "bag", "money", "card", "passport", "id", "phone", "mobile", "document",
                                 "பணப்பை", "பர்ஸ்", "பணம்", "பை", "பாஸ்போர்ட்", "போன்", "அட்டை", "ஆவணம்"]) or
            "காணவில்லை" in q or "தொலைந்து" in q or "tholanchiduchu" in q
        )
        if is_lost:
            if style == "ta_en":
                travel_line = (
                    "\n5. **Passport / Foreign Travel Documents:** நீங்க வெளிநாட்டிலிருந்து பயணம் செய்து வந்திருந்தால், Passport அல்லது Visa தொலைந்திருந்தால், Police CSR நகலுடன் உங்கள் நாட்டின் **Embassy / Consulate** (Chennai அல்லது New Delhi)-ஐ உடனே தொடர்பு கொள்ளவும்."
                    if is_travel else ""
                )
                reply_text = f"""பயப்படாதீர்கள் — முதலில் இந்த steps-ஐ உடனே செய்யுங்கள்:

### உடனடியாக செய்ய வேண்டியவை{loc_plain}:
1. **Bank Cards & UPI Block பண்ணுங்க:** Wallet-ல் Debit/Credit Card அல்லது Phone இருந்தால், உடனே bank helpline-க்கு call செய்து cards-ஐ block பண்ணுங்க.
2. **Police-ல் Lost Report பதிவு பண்ணுங்க:**{loc_ta} **Police Station**-க்கு நேரில் சென்று புகார் கொடுங்கள் (Emergency: **112** அல்லது **100**). Online-ல் **TN Police e-Lost Report** (`eservices.tnpolice.gov.in`) மூலமாகவும் புகார் பதிவு செய்து **CSR / acknowledgement copy** வாங்கி வையுங்கள்.
3. **கடைசியாக பார்த்த இடத்தை Check பண்ணுங்க:** Bus, train, auto, hotel, அல்லது station counter-ல் உடனே சொல்லுங்கள்; அந்த இடத்தில் CCTV இருந்தால் police மூலம் check செய்ய உதவியாக இருக்கும்.
4. **Documents & Travel Proof பாதுகாக்கவும்:** Travel ticket, hotel bill, Aadhaar/Passport copy, மற்றும் wallet-ல் இருந்த பொருட்களின் list-ஐ எழுதி வையுங்கள்.{travel_line}

### முக்கிய உதவி எண்கள் (Free / 24x7):
• **Emergency / Police:** `112` / `100`
• **Online Fraud / Card Misuse:** `1930` (`cybercrime.gov.in`)
• **Free Legal Help (NALSA):** `15100`

உங்க wallet-ல் **ID card, passport, ATM card, அல்லது phone** ஏதாவது இருந்ததா? சொன்னால் அதற்கான exact next steps சொல்கிறேன்."""
                steps = [
                    "Block any bank/ATM cards or UPI linked to items inside the wallet immediately.",
                    f"Report the lost wallet at the nearest Police Station{loc_en} or file an online TN Police e-Lost Report (eservices.tnpolice.gov.in).",
                    "Keep travel tickets, ID copies, and your Police CSR/receipt safe."
                ]
            elif style == "ta":
                travel_line = (
                    "\n5. **கடவுச்சீட்டு / வெளிநாட்டு பயண ஆவணங்கள்:** வெளிநாட்டிலிருந்து பயணம் செய்திருந்தால், காவல்துறை ரசீதுடன் உங்கள் நாட்டின் தூதரகத்தை (Embassy / Consulate - சென்னை அல்லது புதுடெல்லி) உடனடியாகத் தொடர்பு கொள்ளவும்."
                    if is_travel else ""
                )
                reply_text = f"""பயப்பட வேண்டாம் — முதலில் இந்த நடவடிக்கைகளை உடனடியாகச் செய்யுங்கள்:

### உடனடியாக செய்ய வேண்டியவை{loc_plain}:
1. **வங்கி அட்டைகள் / UPI முடக்கம்:** பணப்பையில் ATM / Credit Card இருந்தால் உடனே உங்கள் வங்கியைத் தொடர்பு கொண்டு அட்டையை முடக்கவும் (block).
2. **காவல் நிலையத்தில் புகார்:**{loc_ta} காவல் நிலையத்திற்குச் சென்று காணாமல் போனதற்கான புகார் அளிக்கவும் (அவசர உதவி: **112** / **100**). அல்லது **தமிழ்நாடு காவல்துறை இணையதளத்தில்** (`eservices.tnpolice.gov.in`) e-Lost Report பதிவு செய்து ரசீதை (CSR) பெற்றுக் கொள்ளவும்.
3. **கடைசியாகப் பயணித்த இடத்தில் விசாரிக்கவும்:** பேருந்து, ரயில், ஆட்டோ அல்லது தங்கிய விடுதியில் உடனடியாகத் தெரிவிக்கவும். CCTV பதிவுகளைப் பார்க்க காவல்துறைக்குத் தகவல் உதவும்.
4. **பயண ஆதாரங்களைப் பாதுகாக்கவும்:** பயணச் சீட்டு, அடையாள அட்டை நகல், பணப்பையில் இருந்த பொருட்களின் பட்டியல் ஆகியவற்றை குறித்து வைக்கவும்.{travel_line}

### முக்கிய உதவி எண்கள்:
• **அவசர உதவி / காவல்துறை:** `112` / `100`
• **வங்கி / ஆன்லைன் பண மோசடி:** `1930`
• **இலவச சட்ட உதவி (NALSA):** `15100`

பணப்பையில் **ATM அட்டை, அடையாள அட்டை, கடவுச்சீட்டு (Passport) அல்லது கைபேசி** இருந்ததா? கூறினால் அதற்கான அடுத்த படிகளைக் கூறுகிறேன்."""
                steps = [
                    "வங்கி அட்டைகள் மற்றும் UPI கணக்குகளை உடனடியாக முடக்கவும்.",
                    f"அருகிலுள்ள காவல் நிலையத்தில்{loc_ta} புகார் அல்லது e-Lost Report பதிவு செய்யவும்.",
                    "பயணச் சீட்டுகள் மற்றும் காவல்துறை ரசீதை (CSR) பாதுகாப்பாக வைக்கவும்."
                ]
            elif style == "ta_tanglish":
                travel_line = (
                    "\n5. **Passport / Travel Papers:** Foreign travel-la passport/visa miss aagiyirundha, police CSR copy-oda unga country Embassy / Consulate (Chennai / New Delhi)-ai contact pannunga."
                    if is_travel else ""
                )
                reply_text = f"""Tension aagadheenga — first indha steps-ai udane pannunga:

### Udane seyya vendiyadhu{loc_plain}:
1. **Bank Cards & UPI block pannunga:** Wallet-la ATM/Credit card irundha udane bank helpline call panni block pannunga.
2. **Police-la Lost Report podunga:**{loc_ta} Police Station-ku poyi complaint kudunga (Emergency: **112** / **100**), illaina **eservices.tnpolice.gov.in** la e-Lost Report register panni **CSR copy** vaangi vainga.
3. **Last-aa paatha edathula check pannunga:** Bus, train, auto, illa hotel-la udane sollunga; CCTV check panna help aagum.
4. **Details & Proof save pannunga:** Travel ticket, hotel bill, and wallet-la irundha items list eludhi vainga.{travel_line}

### Help Numbers:
• **Police / Emergency:** `112` / `100`
• **Card / Online Fraud:** `1930`
• **Free Legal Help:** `15100`

Unga wallet-la **ID card, passport, ATM card, illa phone** edhavadhu irundhucha? Sollunga, next exact step solren."""
                steps = [
                    "Block any bank cards/UPI linked to items in the wallet.",
                    f"File a Police complaint or e-Lost Report{loc_en}.",
                    "Keep travel tickets and the CSR copy safe."
                ]
            else:
                travel_line = (
                    "\n5. **Passport / Foreign Travel Documents:** If you are traveling from abroad and lost your passport or visa, contact your **Embassy or Consulate** (Chennai / New Delhi) right away with a copy of the police lost report."
                    if is_travel else ""
                )
                reply_text = f"""Don't panic — here is what you should do right away:

### Immediate Steps{loc_plain}:
1. **Block Cards & UPI:** If the wallet had any debit/credit cards or IDs linked to banking, call your bank's 24x7 helpline immediately to block them.
2. **File a Police Lost Report:** Visit the nearest Police Station{loc_en} (or call **112** / **100**). You can also submit an online **e-Lost Report** on the Tamil Nadu Police Citizen Portal (`eservices.tnpolice.gov.in`) and save the **CSR / acknowledgement copy**.
3. **Alert Where You Last Saw It:** Inform the bus/train/auto/hotel staff immediately so they can hold found items or preserve CCTV footage.
4. **Keep Supporting Records:** Save your travel tickets, booking receipts, ID copies, and a quick list of what was inside the wallet.{travel_line}

### Free 24x7 Helplines:
• **Emergency / Police:** `112` / `100`
• **Financial / Card Fraud:** `1930` (`cybercrime.gov.in`)
• **Free Legal Aid (NALSA):** `15100`

Were any **bank cards, ID cards, passport, or a phone** inside the wallet? Let me know and I'll guide you on the exact next step."""
                steps = [
                    "Block any bank cards or payment apps immediately.",
                    f"File a Police Lost Report{loc_en} or online via eservices.tnpolice.gov.in.",
                    "Keep travel records and the CSR acknowledgement safely."
                ]

            return {
                "reply": reply_text,
                "understanding": f"Lost wallet / belongings assistance{loc_plain}",
                "steps": steps,
                "evidence": [
                    "List of items lost (cash, cards, IDs, passport/visa)",
                    "Travel tickets, hotel receipts, and last known location/time",
                    "Police Lost Report / CSR acknowledgement copy"
                ]
            }

        # Scenario 2: Theft / stolen phone / robbery
        theft_words = ["stolen", "theft", "robbed", "snatched", "steal", "திருட்டு", "திருடி", "பறித்து", "thiruditanga", "thirudu"]
        if any(w in q for w in theft_words):
            is_phone = any(w in q for w in ["phone", "mobile", "போன்", "கைபேசி"])
            if style in ("ta", "ta_en", "ta_tanglish"):
                phone_note = "\n• **Phone திருடப்பட்டிருந்தால்:** SIM card block பண்ணி, `ceir.gov.in` தளத்தில் **IMEI number** கொடுத்து phone-ஐ block பண்ணுங்க." if is_phone else ""
                reply_text = f"""இது கடுமையான விஷயம் — உடனடியாக இந்த steps-ஐ செய்யுங்கள்{loc_plain}:

1. **Emergency Call:** உடனே **112** அல்லது **100** அழைக்கவும் (பாதுகாப்பான இடத்திற்கு செல்லவும்).
2. **Police FIR / CSR:**{loc_ta} காவல் நிலையத்தில் எழுத்துப்பூர்வ புகார் கொடுத்து **FIR / CSR copy** கட்டாயம் வாங்குங்கள்.
3. **ஆதாரங்களை சேகரிக்கவும்:** சம்பவம் நடந்த நேரம், இடம், அருகில் உள்ள CCTV, சாட்சிகள் விவரங்களை குறித்து வையுங்கள்.{phone_note}
4. **Bank / UPI பாதுகாப்பு:** Phone அல்லது card போயிருந்தால் உடனே bank-ல் block பண்ணுங்க; பணம் திருடப்பட்டிருந்தால் **1930** அழைக்கவும்.

உதவி தேவைப்பட்டால் இங்கேயே நடந்ததைச் சொல்லுங்க — complaint draft செய்யவும் உதவுகிறேன்."""
            else:
                phone_note = "\n• **If your phone was stolen:** Block the SIM immediately and block your phone's **IMEI** at `ceir.gov.in`." if is_phone else ""
                reply_text = f"""I'm sorry this happened. Please take these steps immediately{loc_plain}:

1. **Call Emergency Services:** Dial **112** or **100** if you are in immediate danger or the incident just happened.
2. **File a Police Complaint (FIR / CSR):** Report at the nearest Police Station{loc_en} and collect your **FIR or CSR receipt**.
3. **Preserve Evidence:** Note the exact time, place, descriptions, nearby CCTV cameras, and any witnesses.{phone_note}
4. **Protect Accounts:** Block any stolen cards/SIMs right away; if money was taken digitally, call **1930** immediately.

Tell me what was taken and whether you're safe — I can help you draft your complaint details too."""
            return {
                "reply": reply_text,
                "understanding": f"Theft / stolen property assistance{loc_plain}",
                "steps": [
                    "Ensure personal safety and call 112/100 if urgent.",
                    f"File an FIR/CSR at the nearest Police Station{loc_en}.",
                    "Block stolen cards, SIM, or phone IMEI (ceir.gov.in) immediately."
                ],
                "evidence": [
                    "Approximate time, exact location, and item details",
                    "Purchase bill / IMEI number / card details (last 4 digits)",
                    "Police FIR/CSR acknowledgement receipt"
                ]
            }

        return None

    def _build_fail_closed_response(
        self,
        query: str,
        language: str,
        category_name: str,
        case_summary: Optional[str] = None
    ) -> Dict[str, Any]:
        style = self._detect_reply_style(query, language)
        location = self._extract_location(query)
        scenario = self._build_scenario_guidance(query, style, location)

        if scenario:
            understanding_text = scenario["understanding"]
            reply_text = scenario["reply"]
            steps = scenario["steps"]
            suggested_evidence = scenario["evidence"]
        elif style == "ta_en":
            understanding_text = "I understand you need help with your situation."
            reply_text = """நீங்கள் சொன்ன பிரச்சனை புரிகிறது — நான் உங்களுக்கு clear-ஆக உதவுகிறேன்.

### சரியான வழிகாட்டுதல் கொடுக்க இந்த 3 details மட்டும் சொல்லுங்க:
1. **என்ன நடந்தது?** (e.g., பணம்/பொருள் தொலைந்தது, மோசடி, சம்பள பிரச்சனை, வாடகை, நிலம், அல்லது குடும்ப பிரச்சனை)
2. **எந்த இடத்தில் / மாவட்டத்தில் நடந்தது?**
3. **உடனடி ஆபத்து அல்லது emergency இருக்கா?**

### உடனடி உதவி எண்கள் (24x7 / Free):
• **Emergency / Police:** `112` / `100`
• **Women Helpline:** `181`
• **Online Fraud / Cybercrime:** `1930` (`cybercrime.gov.in`)
• **Free Legal Aid (NALSA):** `15100`

நீங்கள் தமிழ், English, அல்லது mixed-ஆக எப்படி வேணாலும் type பண்ணலாம் — நான் அதற்கேற்ற மாதிரி step-by-step சொல்கிறேன்."""
            suggested_evidence = [
                "Relevant receipts, bills, or transaction details",
                "Messages, emails, or notices related to the issue",
                "ID proof and a short timeline of what happened"
            ]
            steps = [
                "Share a brief summary of what happened, where it happened, and when.",
                "Keep any receipts, screenshots, or notices safely.",
                "Call 112 (emergency), 1930 (online fraud), or 15100 (free legal aid) if urgent."
            ]
        elif style == "ta":
            understanding_text = "உங்கள் பிரச்சனையைப் புரிந்துகொண்டேன் — உங்களுக்கு சரியான வழிகாட்டுதலை அளிக்கிறேன்."
            reply_text = """உங்கள் நிலைமை புரிகிறது. உங்களுக்குத் துல்லியமான வழிகாட்டுதல் அளிக்க கீழே உள்ள விவரங்களைக் கூறவும்:

### மேலும் சில விவரங்கள்:
1. **என்ன நடந்தது?** (எ.கா., பணம்/பொருள் காணாமல் போனது, மோசடி, சம்பளப் பிரச்சனை, வாடகை, நிலத் தகராறு, அல்லது குடும்பப் பிரச்சனை)
2. **எந்த மாவட்டம் / இடத்தில் நடந்தது?**
3. **உடனடி உதவி / ஆபத்து உள்ளதா?**

### முக்கிய இலவச உதவி எண்கள் (24x7):
• **அவசர உதவி / காவல்துறை:** `112` / `100`
• **மகளிர் உதவி எண்:** `181`
• **இணைய / வங்கி மோசடி:** `1930`
• **இலவச சட்ட உதவி (NALSA):** `15100`

உங்களிடம் உள்ள ரசீதுகள், குறுஞ்செய்திகள், அல்லது ஆவணங்களைப் பாதுகாப்பாக வையுங்கள். விவரங்களைப் பகிர்ந்தால் அடுத்த கட்ட நடவடிக்கைகளை தெளிவாகக் கூறுகிறேன்."""
            suggested_evidence = [
                "தொடர்புடைய ரசீதுகள், பில்கள் மற்றும் பரிவர்த்தனை ஆதாரங்கள்",
                "சம்பவம் தொடர்பான குறுஞ்செய்திகள், கடிதங்கள் அல்லது நோட்டீஸ்",
                "அடையாளச் சான்று நகல் மற்றும் நிகழ்வுகளின் சுருக்கமான குறிப்பு"
            ]
            steps = [
                "என்ன நடந்தது, எங்கே, எப்போது என்ற விவரங்களைச் சுருக்கமாகக் கூறவும்.",
                "ரசீதுகள், ஸ்கிரீன்ஷாட்கள் மற்றும் ஆவணங்களைப் பாதுகாப்பாக வைக்கவும்.",
                "அவசரமாக இருந்தால் 112 (காவல்துறை), 1930 (மோசடி) அல்லது 15100 (இலவச சட்ட உதவி) அழைக்கவும்."
            ]
        elif style == "ta_tanglish":
            understanding_text = "Unga problem puriyudhu — clear-aa guide panren."
            reply_text = """Unga situation puriyudhu. Exact guidance kudukka indha 3 vishayam mattum sollunga:

1. **Enna nadandhuchu?** (e.g., wallet/phone lost, online fraud, salary issue, rent, land, family issue)
2. **Endha district / place-la nadandhuchu?**
3. **Udane emergency edhavadhu irukka?**

### Free Help Numbers (24x7):
• **Police / Emergency:** `112` / `100`
• **Women Helpline:** `181`
• **Online Fraud:** `1930`
• **Free Legal Aid (NALSA):** `15100`

Bills, messages, or screenshots edhavadhu irundha safe-aa vainga. Details sonna next step-by-step solren."""
            suggested_evidence = [
                "Receipts, bills, or transaction details",
                "Related messages, emails, or notices",
                "ID proof and short timeline of events"
            ]
            steps = [
                "Share briefly what happened, where, and when.",
                "Save receipts, screenshots, and related documents.",
                "Use 112 (emergency), 1930 (online fraud), or 15100 (free legal aid) if urgent."
            ]
        elif style == "hi":
            understanding_text = "मैं आपकी समस्या समझता हूँ — मैं आपको सही कदम बताने में मदद करूँगा।"
            reply_text = """मैं आपकी स्थिति समझ गया हूँ। आपको सटीक मार्गदर्शन देने के लिए कृपया यह जानकारी बताएं:

1. **क्या हुआ?** (जैसे: पर्स/फोन खोना, ऑनलाइन धोखाधड़ी, वेतन विवाद, किराया, संपत्ति, या घरेलू समस्या)
2. **यह किस शहर / जिले में हुआ?**
3. **क्या यह अभी तुरंत आपात स्थिति है?**

### मुफ़्त 24x7 हेल्पलाइन नंबर:
• **आपातकाल / पुलिस:** `112` / `100`
• **महिला हेल्पलाइन:** `181`
• **ऑनलाइन धोखाधड़ी:** `1930`
• **मुफ़्त कानूनी सहायता (NALSA):** `15100`"""
            suggested_evidence = [
                "संबंधित रसीदें, बिल एवं लेनदेन विवरण",
                "घटना से संबंधित संदेश या पत्र",
                "पहचान प्रमाण पत्र"
            ]
            steps = [
                "क्या हुआ, कहाँ और कब — संक्षेप में बताएं।",
                "सभी रसीदें, स्क्रीनशॉट और दस्तावेज़ सुरक्षित रखें।",
                "आपात स्थिति में 112, ऑनलाइन धोखाधड़ी में 1930 या कानूनी सहायता के लिए 15100 पर कॉल करें।"
            ]
        else:
            understanding_text = "I understand you need help with your situation."
            reply_text = """I hear you — let me help you figure out the best next steps.

### To give you exact guidance, please share:
1. **What happened?** (e.g., lost wallet/phone, online scam, unpaid salary, landlord issue, property dispute, or safety concern)
2. **Where did it happen?** (city / district)
3. **Is this an immediate emergency?**

### Free 24x7 Helplines:
• **Emergency / Police:** `112` / `100`
• **Women Helpline:** `181`
• **Cyber / Online Fraud:** `1930` (`cybercrime.gov.in`)
• **Free Legal Aid (NALSA):** `15100`

Keep any receipts, screenshots, or documents safe, and share a few more details whenever you're ready."""
            suggested_evidence = [
                "Relevant transaction records, receipts, or application slips",
                "Chronological communications, messages, or notices received",
                "Identity proof and any available supporting records"
            ]
            steps = [
                "Share a brief summary of what happened, where, and when.",
                "Keep all relevant receipts, screenshots, and documents safe.",
                "For urgent help, call 112 (Police), 1930 (Online Fraud), or 15100 (Free Legal Aid)."
            ]

        return {
            "language": style,
            "understanding": understanding_text,
            "problemUnderstanding": understanding_text,
            "category": category_name,
            "severity": "HIGH" if category_name in ["DOMESTIC_VIOLENCE", "WOMEN_SAFETY", "CRIMINAL_COMPLAINT"] or scenario else "MEDIUM",
            "legal_position": {
                "summary": understanding_text,
                "applicable_laws": []
            },
            "applicableLaw": None,
            "section": None,
            "explanation": understanding_text,
            "sections": [],
            "laws": [],
            "possible_consequences": [],
            "groundedPenalty": "General practical guidance — confirm specific legal sections with a legal professional.",
            "what_you_can_do_now": steps,
            "documents_required": [],
            "documents": [],
            "suggestedEvidence": suggested_evidence,
            "where_to_complain": [],
            "recommendedAuthority": None,
            "authorityVerified": False,
            "procedure": steps,
            "nextSteps": steps,
            "expected_next_steps": steps,
            "emergency": category_name in ["DOMESTIC_VIOLENCE", "WOMEN_SAFETY"],
            "human_review_required": True,
            "confidence": 0.72 if scenario else 0.55,
            "citations": [],
            "reply": reply_text,
            "answer": reply_text,
            "disclaimer": "This information is for general guidance and is not a substitute for advice from a qualified lawyer.",
            "provider": "contextual_guidance" if scenario else "fail_closed_guard",
            "grounded": False
        }

    def _build_deterministic_fallback(
        self,
        query: str,
        retrieval_result: RAGRetrievalResult,
        language: str,
        category_name: str,
        recommended_authority: str,
        required_documents: List[str],
        case_summary: Optional[str] = None
    ) -> Dict[str, Any]:
        style = self._detect_reply_style(query, language)
        location = self._extract_location(query)
        scenario = self._build_scenario_guidance(query, style, location)
        # If the user describes an urgent real-world lost-item/theft scenario, always give the clear actionable plan
        if scenario and category_name in ("GENERAL_LEGAL_AID", "CRIMINAL_COMPLAINT"):
            return self._build_fail_closed_response(query, style, category_name, case_summary)

        chunks = retrieval_result.top_k_chunks
        if not chunks:
            return self._build_fail_closed_response(query, style, category_name, case_summary)

        first_chunk = chunks[0]
        act_name = first_chunk.act_name
        sec_name = f"Section {first_chunk.section}" if first_chunk.section else "Relevant Law"
        explanation = first_chunk.text[:280].strip() + ("..." if len(first_chunk.text) > 280 else "")

        sections = []
        for c in chunks[:2]:
            s_name = f"Section {c.section}" if c.section else "Relevant Law"
            sections.append({
                "act": c.act_name,
                "section": c.section,
                "title": s_name,
                "relevance": f"Applicable under {c.act_name}",
                "source": c.source
            })

        summary = case_summary.strip() if (case_summary and len(case_summary.strip()) > 5) else query.strip()
        authority = recommended_authority
        docs = required_documents
        steps = [
            "Keep all relevant bills, messages, and supporting documents organized.",
            f"Submit a written complaint or request to {authority}.",
            "Save your acknowledgement / reference number to track progress."
        ]
        penalty = f"Legal remedies available under {act_name}."

        if style in ("ta", "ta_en"):
            docs_formatted = "\n".join([f"• {d}" for d in docs])
            steps_ta = [
                "தொடர்புடைய ரசீதுகள், குறுஞ்செய்திகள் மற்றும் ஆதார ஆவணங்களை வரிசைப்படுத்தி வைக்கவும்.",
                f"**{authority}** அலுவலகத்தில் எழுத்துப்பூர்வ புகார் அளிக்கவும்.",
                "புகார் ரசீது / reference number-ஐ பாதுகாப்பாக வைத்திருந்து நிலையை சரிபார்க்கவும்."
            ] if style == "ta_en" else [
                "தொடர்புடைய ரசீதுகள், குறுஞ்செய்திகள் மற்றும் ஆதார ஆவணங்களைத் தயாராக வைக்கவும்.",
                f"**{authority}** அலுவலகத்தில் எழுத்துப்பூர்வ புகார் அளிக்கவும்.",
                "புகார் ஒப்புகை எண்ணைப் பாதுகாப்பாக வைத்திருந்து நிலையைத் தொடரவும்."
            ]
            steps_formatted = "\n".join([f"{i+1}. {s}" for i, s in enumerate(steps_ta)])
            header_law = "### பொருந்தும் சட்டம் & பிரிவு:" if style == "ta" else "### Relevant Law & Section:"
            header_auth = "### யாரை அணுக வேண்டும்:" if style == "ta" else "### Where to Go:"
            header_docs = "### தேவையான ஆவணங்கள்:" if style == "ta" else "### Documents to Keep Ready:"
            header_steps = "### அடுத்த கட்ட நடவடிக்கைகள்:" if style == "ta" else "### Next Steps:"
            formatted_reply = f"""{header_law}
• **{act_name}** ({sec_name}): {explanation}

{header_auth}
• **{authority}**

{header_docs}
{docs_formatted}

{header_steps}
{steps_formatted}"""
            steps = steps_ta
        elif style == "ta_tanglish":
            docs_formatted = "\n".join([f"• {d}" for d in docs])
            steps_tl = [
                "Bills, messages, proofs ellam neat-aa ready-aa vainga.",
                f"**{authority}** kitta written complaint kodunga.",
                "Acknowledgement / reference number safe-aa vaichu status track pannunga."
            ]
            steps_formatted = "\n".join([f"{i+1}. {s}" for i, s in enumerate(steps_tl)])
            formatted_reply = f"""### Applicable Law & Section:
• **{act_name}** ({sec_name}): {explanation}

### Enga Complaint Podalam:
• **{authority}**

### Thevaiyaana Documents:
{docs_formatted}

### Next Steps:
{steps_formatted}"""
            steps = steps_tl
        elif style == "hi":
            docs_formatted = "\n".join([f"• {d}" for d in docs])
            steps_hi = [
                "सभी रसीदें, संदेश और सहायक दस्तावेज़ संभालकर रखें।",
                f"**{authority}** में लिखित शिकायत दर्ज करें।",
                "शिकायत की रसीद / संदर्भ संख्या सुरक्षित रखें।"
            ]
            steps_formatted = "\n".join([f"{i+1}. {s}" for i, s in enumerate(steps_hi)])
            formatted_reply = f"""### लागू कानून और धारा:
• **{act_name}** ({sec_name}): {explanation}

### कहाँ शिकायत करें:
• **{authority}**

### ज़रूरी दस्तावेज़:
{docs_formatted}

### अगले कदम:
{steps_formatted}"""
            steps = steps_hi
        else:
            docs_formatted = "\n".join([f"• {d}" for d in docs])
            steps_formatted = "\n".join([f"{i+1}. {s}" for i, s in enumerate(steps)])
            formatted_reply = f"""### Relevant Law & Section:
• **{act_name}** ({sec_name}): {explanation}

### Where to Approach:
• **{authority}**

### Documents to Keep Ready:
{docs_formatted}

### Recommended Next Steps:
{steps_formatted}"""

        return {
            "language": language,
            "understanding": summary,
            "problemUnderstanding": summary,
            "category": category_name,
            "severity": "HIGH" if category_name in ["DOMESTIC_VIOLENCE", "WOMEN_SAFETY", "CRIMINAL_COMPLAINT"] else "MEDIUM",
            "legal_position": {
                "summary": summary,
                "applicable_laws": [act_name]
            },
            "applicableLaw": act_name,
            "section": first_chunk.section,
            "explanation": explanation,
            "sections": sections,
            "possible_consequences": [{"description": penalty, "legal_basis": act_name, "source": first_chunk.source}],
            "groundedPenalty": penalty,
            "what_you_can_do_now": steps,
            "documents_required": docs,
            "documents": docs,
            "where_to_complain": [authority],
            "recommendedAuthority": authority,
            "procedure": steps,
            "nextSteps": steps,
            "expected_next_steps": steps,
            "emergency": category_name in ["DOMESTIC_VIOLENCE", "WOMEN_SAFETY"],
            "human_review_required": False,
            "confidence": 0.88,
            "citations": [],
            "reply": formatted_reply,
            "answer": formatted_reply,
            "disclaimer": "This information is for general legal-aid guidance based on retrieved reference sources (verify exact statutory provisions with a qualified legal professional).",
            "provider": "deterministic_rag",
            "grounded": True
        }


llm_router = LLMRouter()
