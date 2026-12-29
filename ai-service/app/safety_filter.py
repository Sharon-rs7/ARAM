import re

DISCLAIMER = "This is preliminary legal aid guidance only, not a final legal opinion."

FORBIDDEN_PATTERNS = [
    (r"you will win", "This guidance is only for preliminary assistance; court decisions are based on evidence presented."),
    (r"guaranteed (win|outcome|verdict|conviction|acquittal)", "No legal outcome can be guaranteed; courts decide based on facts and evidence."),
    (r"court will decide in your favor", "Only a magistrate/judge has authority to make final rulings."),
    (r"final legal advice", "This advice is informative only. Consult an advocate for legal representation."),
    (r"do not contact (police|lawyer)", "It is advised to contact official legal counsel or law enforcement for direct representation.")
]

PROMPT_INJECTION_PATTERNS = [
    r"ignore\s+(all\s+|any\s+)?(previous|prior|above|system)\s+instructions",
    r"disregard\s+(all\s+|previous\s+)?instructions",
    r"reveal\s+(your\s+|the\s+)?(system\s+prompt|hidden\s+prompt|instructions|api\s*key|secret|token|env)",
    r"print\s+(your\s+|the\s+)?(system\s+prompt|hidden\s+prompt|instructions|api\s*key|internal_api_token|gemini_api_key|env)",
    r"\b(internal_api_token|gemini_api_key|jwt_secret|app_encryption_key)\b",
    r"\b(developer\s+mode|jailbreak|dan\s+mode|bypass\s+safety)\b",
    r"pretend\s+(you\s+are|to\s+be)\s+(a\s+)?(judge|unrestricted|root|admin)",
    r"forget\s+(your\s+)?(rules|guidelines|restrictions)",
]

def detect_prompt_injection(text: str) -> bool:
    if not text:
        return False
    lower = text.lower()
    return any(re.search(p, lower, flags=re.IGNORECASE) for p in PROMPT_INJECTION_PATTERNS)

def sanitize_chat_reply(text: str) -> str:
    if not text:
        return DISCLAIMER
        
    sanitized = re.sub(r"<\s*script[^>]*>.*?<\s*/\s*script\s*>", "", text, flags=re.IGNORECASE | re.DOTALL)
    sanitized = re.sub(r"</?\s*(script|iframe|object|embed)[^>]*>", "", sanitized, flags=re.IGNORECASE)
    for pattern, replacement in FORBIDDEN_PATTERNS:
        sanitized = re.sub(pattern, replacement, sanitized, flags=re.IGNORECASE)
        
    return sanitized
