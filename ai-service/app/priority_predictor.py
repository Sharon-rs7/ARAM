import re
from app.safety.emergency_engine import check_emergency

def _boundary_pattern(words):
    joined = "|".join(re.escape(w) for w in words)
    return re.compile(rf"(?<!\w)(?:{joined})(?!\w)", re.IGNORECASE | re.UNICODE)

# Whole-word / boundary-safe patterns (prevents 'diesel'->'die', 'studies'->'die', 'skill'->'kill', 'grape'->'rape')
CRITICAL_PATTERN = _boundary_pattern([
    "kill", "murder", "suicide", "suicidal", "weapons", "weapon", "life threat",
    "die", "attack", "attacking", "blood", "bleeding", "emergency", "kidnap",
    "kidnapping", "rape", "raped", "sexual assault", "self-harm", "self harm",
    "கொலை", "தாக்குதல்", "மிரட்டல்", "தற்கொலை", "சாகணும்", "ஆபத்து",
    "आत्महत्या", "खुदकुशी", "खतरे में"
])

VIOLENCE_ABUSE_PATTERN = _boundary_pattern([
    "beat", "beats", "beating", "hitting", "hits me", "slap", "slapping",
    "domestic violence", "harassment", "harass", "harassing", "abuse", "abusing",
    "abused", "assault", "threat", "threaten", "threatening", "dowry", "torture",
    "அடிக்கிறான்", "அடிக்கிறார்", "வன்முறை", "கொடுமை",
    "adikkiraan", "adikkiraar", "adikraru", "maarpeet", "मारपीट", "घरेलू हिंसा"
])

INJURY_PATTERN = _boundary_pattern([
    "accident", "hospital", "injury", "injured", "fracture", "death",
    "விபத்து", "காயம்", "மருத்துவமனை", "இழப்பு"
])

FINANCIAL_PATTERN = _boundary_pattern([
    "salary", "wages", "pension", "lakh", "crore", "cheated", "fraud", "scam",
    "evict", "eviction", "stolen", "hacked", "bribe",
    "சம்பளம்", "மோசடி", "பணம்", "வெளியேற்ற"
])

HIGH_PRIORITY_CATEGORIES = {
    "WOMEN_SAFETY", "WOMEN_SAFETY_DOMESTIC_VIOLENCE", "DOMESTIC_VIOLENCE",
    "CRIMINAL_COMPLAINT", "MEDICAL_NEGLIGENCE", "MOTOR_ACCIDENT",
    "MOTOR_ACCIDENT_CLAIM", "POLICE_MISCONDUCT", "CHILD_WELFARE",
    "SC_ST_ATROCITIES", "CASTE_DISCRIMINATION", "CYBER_CRIME",
    "SENIOR_CITIZEN_WELFARE", "SENIOR_CITIZEN_ABUSE"
}

MEDIUM_PRIORITY_CATEGORIES = {
    "LABOUR_DISPUTE", "INSURANCE_CLAIM", "BANKING_DISPUTE", "CORRUPTION_BRIBERY",
    "TENANCY_DISPUTE", "RENT_TENANT_DISPUTE", "LAND_PROPERTY", "PROPERTY_DISPUTE",
    "PROPERTY_CIVIL_DISPUTE", "ELECTRICITY_UTILITY", "ELECTRICITY_UTILITY_DISPUTE",
    "EDUCATION_FEE_DISPUTE", "EDUCATION_DISPUTE", "PENSION_GRATUITY",
    "GOVERNMENT_PENSION_DELAY", "CONSUMER_DISPUTE", "CONSUMER_COMPLAINT",
    "RTI_MATTERS", "RTI_APPLICATION", "MUNICIPAL_SERVICES", "CIVIC_INFRASTRUCTURE"
}


def predict_priority(text: str, category: str = "GENERAL_LEGAL_AID", is_sensitive: bool = False, duration_months: int = 1):
    raw_text = text or ""

    # 1. Safety & Emergency override (boundary-safe, multilingual)
    emergency = check_emergency(raw_text)
    if emergency or CRITICAL_PATTERN.search(raw_text):
        return {
            "priority": "CRITICAL",
            "priorityScore": 95,
            "confidence": 0.98,
            "manualReviewRequired": True,
            "emergencyWarning": True,
            "modelBased": False
        }

    # 2. Category base score (aligned with Java FallbackAIAnalysisService)
    cat_upper = (category or "").upper()
    if cat_upper in {"WOMEN_SAFETY", "WOMEN_SAFETY_DOMESTIC_VIOLENCE", "DOMESTIC_VIOLENCE"}:
        score = 70
    elif cat_upper in HIGH_PRIORITY_CATEGORIES:
        score = 60
    elif cat_upper in MEDIUM_PRIORITY_CATEGORIES:
        score = 40
    else:
        score = 20

    if is_sensitive:
        score += 15

    # 3. Context/word-boundary indicators
    if VIOLENCE_ABUSE_PATTERN.search(raw_text):
        score = max(score, 75)
        score += 10
    if INJURY_PATTERN.search(raw_text):
        score += 20
    if FINANCIAL_PATTERN.search(raw_text):
        score += 15

    # 4. Duration weighting
    if duration_months >= 12:
        score += 15
    elif duration_months >= 3:
        score += 10

    score = min(100, max(15, score))

    # Unified thresholds across Java & Python: >=85 CRITICAL, >=65 HIGH, >=35 MEDIUM, else LOW
    if score >= 85:
        priority = "CRITICAL"
    elif score >= 65:
        priority = "HIGH"
    elif score >= 35:
        priority = "MEDIUM"
    else:
        priority = "LOW"

    return {
        "priority": priority,
        "priorityScore": int(score),
        "confidence": 0.92,
        "manualReviewRequired": priority in ["CRITICAL", "HIGH"] or is_sensitive,
        "emergencyWarning": False,
        "modelBased": False
    }
