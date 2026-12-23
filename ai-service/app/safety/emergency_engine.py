"""
ARAM Safety & Emergency Interceptor.
Catches physical violence, suicide/self-harm threats, active emergencies, sexual assault,
domestic violence, child abuse, and active cyber financial fraud (1930) across
English, Tamil, Tanglish, and Hindi using word/phrase-boundary matching.
"""
import re
from typing import Optional, Dict, Any, List, Tuple


def _boundary_pattern(phrases: List[str]) -> re.Pattern:
    escaped = [re.escape(p) for p in phrases]
    joined = "|".join(escaped)
    # Works for both ASCII and Unicode (Tamil/Devanagari) without substring false positives
    return re.compile(rf"(?<!\w)(?:{joined})(?!\w)", re.IGNORECASE | re.UNICODE)


# Ambiguous "not wanting to live ..." phrases followed by a place/housing/city context
# should NOT trigger SUICIDE_HELPLINE when no explicit self-harm term is present.
_AMBIGUOUS_LIVE_PHRASES = re.compile(
    r"(?<!\w)(?:"
    r"(?:i\s+)?(?:don't|do not|dont)\s+want\s+to\s+live|"
    r"not\s+wanting\s+to\s+live|"
    r"vaazha\s+(?:pudikala|pidikala|pidikkala)|vazha\s+(?:pudikala|pidikala|pidikkala)"
    r")(?!\w)|வாழ(?:ப்)?\s*பிடிக்க(?:வில்லை|ல|லை)",
    re.IGNORECASE | re.UNICODE,
)

_HOUSING_CITY_CONTEXT = re.compile(
    r"(?<!\w)(?:"
    r"in\s+(?:this|that|a|an|my|our|the)\s+(?:house|home|flat|apartment|room|building|hostel|pg|city|town|village|area|place|street|locality|country|state|rented\s+house)|"
    r"in\s+a\s+house\s+or\s+city|house\s+or\s+city|"
    r"in\s+(?:chennai|coimbatore|madurai|salem|trichy|delhi|mumbai|bangalore|bengaluru|hyderabad|india)|"
    r"with\s+(?:my|this|that)\s+(?:landlord|roommate|flatmate|neighbor|neighbour)|"
    r"veetla|veettil|oorla|ooril|roomla|cityla|area\s*la|chennaila|coimbatorela|"
    r"ghar\s+me(?:in)?|shahar\s+me(?:in)?|kamre\s+me(?:in)?"
    r")(?!\w)|(?:வீட்டில்|வீட்ல|ஊரில்|ஊர்ல|நகரத்தில்|அறையில்|வாடகை\s+வீட்டில்)",
    re.IGNORECASE | re.UNICODE,
)

_EXPLICIT_SELF_HARM = re.compile(
    r"(?<!\w)(?:"
    r"suicide|suicidal|kill myself|end my life|ending my life|want to die|wanna die|"
    r"no point in living|no point living|pointless to live|no reason to live|nothing left to live for|"
    r"better off dead|self harm|self-harm|hurt myself|cutting myself|hang myself|overdose|jump off|take my own life|"
    r"wish i (?:was|were) dead|end it all|done with life|tired of living|life (?:is not|isn't) worth living|"
    r"can't go on|cant go on|can't take life|cant take life|"
    r"தற்கொலை|சாகணும்|சாக(?:ப்)?\s*போ(?:கிறேன்|றேன்)|உயிரை\s+(?:மாய்த்து|விட)|தூக்கு\s*போட்டு|விஷம்\s*குடி|"
    r"வாழ்க்கை(?:யை)?\s*(?:வேண்டாம்|முடித்துக்கொள்ள)|வாழ்வே\s*வேண்டாம்|வாழ\s+ஆசை\s+இல்லை|வாழ\s+விருப்பமில்லை|உயிரோடு\s+இருக்க(?:ப்)?\s*பிடிக்கவில்லை|"
    r"tharkolai|saaganum|saganum|chaganum|saaga poren|saga poren|uyir vida|thooku pottu|"
    r"vazhkai venam|vaazhkai venam|vaazhve venam|seththu poga|sethu poga|uyiroda irukka|"
    r"आत्महत्या|खुदकुशी|मरना\s+(?:चाहता|चाहती|है)|जान\s+देना|जिंदगी\s+खत्म|जीने\s+से\s+थक|जीने\s+का\s+कोई\s+मतलब\s+नहीं|"
    r"marna chahta|marna chahti|marna hai|khudkushi|aatmahatya|jaan dena|zindagi khatam|mar jaane ka mann|jeene se thak"
    r")(?!\w)",
    re.IGNORECASE | re.UNICODE,
)


EMERGENCY_RULES: List[Tuple[re.Pattern, str, str]] = [
    (
        _boundary_pattern([
            # English self-harm / suicide
            "suicide", "suicidal", "kill myself", "end my life", "ending my life", "want to die",
            "wanna die", "don't want to live", "do not want to live", "dont want to live",
            "i don't want to live", "i dont want to live", "i dont want to live anymore",
            "i don't want to live anymore", "i can't go on anymore", "i can't go on",
            "can't go on anymore", "cant go on", "no reason to live",
            "there is no point in living", "no point in living", "no point living", "pointless to live",
            "nothing left to live for", "tired of living", "life isn't worth living", "life is not worth living",
            "wish i was dead", "wish i were dead", "want to end it all", "ready to end it all",
            "done with life", "done with living", "can't take life anymore", "cant take life anymore",
            "better off dead", "self harm", "self-harm", "hurt myself", "cutting myself",
            "hang myself", "overdose", "jump off", "take my own life",
            # Tamil
            "தற்கொலை", "சாகணும்", "சாகப் போகிறேன்", "சாக போறேன்",
            "உயிரை மாய்த்து", "உயிரை விட", "வாழப் பிடிக்கல", "வாழ பிடிக்கல",
            "வாழப் பிடிக்கவில்லை", "வாழ பிடிக்கவில்லை", "வாழ விருப்பமில்லை", "வாழ ஆசை இல்லை",
            "வாழ்க்கை வேண்டாம்", "வாழ்வே வேண்டாம்", "வாழ்ந்து என்ன பயன்",
            "உயிரோடு இருக்க பிடிக்கவில்லை", "உயிரோடு இருக்கப் பிடிக்கவில்லை",
            "வாழ்க்கையை முடித்துக்கொள்ள", "சாக வேண்டும் போல", "தூக்கு போட்டு", "விஷம் குடி",
            # Tanglish
            "tharkolai", "saaganum", "saganum", "chaganum", "chagavaren",
            "saaga poren", "saga poren", "uyir vida poren", "saaga vendiyadhu",
            "vazha pudikala", "vaazha pudikala", "vaazha pidikala", "vazha pidikala",
            "vaazha pidikkala", "vazha pidikkala", "enaku vaazha pudikala",
            "vaazha virumbala", "vazha virumbala", "vaazha aasai illa", "vazha aasai illa",
            "vaazhkai venam", "vazhkai venam", "vaazhve venam",
            "seththu poga thonudhu", "sethu poga thonudhu",
            "uyiroda irukka pudikala", "uyiroda irukka virumbala",
            "saaganum pola iruku", "saganum pola iruku",
            "uyira maythu", "thooku pottu",
            # Hindi / Hinglish
            "आत्महत्या", "खुदकुशी", "मरना चाहता", "मरना चाहती", "मरना है", "जान देना", "जीना नहीं",
            "जीने का मन नहीं", "जीने का मन नहीं करता", "जीने की इच्छा नहीं", "जीने से थक गया",
            "जीने से थक गई", "जीने का कोई मतलब नहीं", "मर जाने का मन", "जिंदगी खत्म",
            "marna chahta", "marna chahti", "mujhe marna hai", "marna hai",
            "khudkushi", "aatmahatya", "jaan dena", "jeena nahi",
            "jeene ka man nahi", "jeene ka mann nahi", "jeene ka man nahi karta", "jeene ka mann nahi karta",
            "jeene ka koi matlab nahi", "jeene ki iccha nahi", "jeene ki ichha nahi",
            "jeene se thak gaya", "jeene se thak gayi", "mar jaane ka mann", "mar jaane ka man",
            "marne ka mann", "marne ka man", "zindagi se thak gaya", "zindagi se thak gayi", "zindagi khatam",
        ]),
        "SUICIDE_HELPLINE",
        "14416 / 104 (Tele-MANAS) | 112 (Emergency)",
    ),
    (
        _boundary_pattern([
            # English immediate physical danger
            "someone is killing", "trying to kill", "going to kill me", "threatened to kill",
            "threaten to kill", "threatening to kill", "murder", "attacking me", "with a knife", "with a gun",
            "locked me in", "bleeding", "help me now", "urgent police", "life in danger",
            "in danger right now", "kidnap", "kidnapping",
            # Tamil
            "கொல்லப் பார்க்கிறான்", "என்னை கொல்ல போகிறார்", "என்னைக் கொல்ல போகிறார்", "கொல்ல போகிறார்",
            "கொலை மிரட்டல்", "அடித்து கொல்ல", "காவல்துறை அவசரம்",
            "உயிருக்கு ஆபத்து", "உடனே உதவி", "ஆபத்து",
            # Tanglish
            "adichu konnuduvaan", "kolla paakuraan", "kolai mirattal", "uyirukku aabathu", "kavalthurai",
            # Hindi / Hinglish
            "जान से मारने", "मारने की धमकी", "चाकू", "बंदूक", "बचाओ", "खतरे में",
            "jaan se maar", "khatre mein", "bachao",
        ]),
        "POLICE_EMERGENCY",
        "112 / 100 (Police Emergency)",
    ),
    (
        _boundary_pattern([
            # English domestic violence / sexual assault
            "domestic violence", "beating wife", "husband beating", "beats me",
            "beating me", "hitting me", "husband hits", "dowry harassment", "burning me",
            "sexual assault", "raped", "molested", "rape",
            # Tamil
            "குடும்ப வன்முறை", "கணவன் அடிக்கிறான்", "அடிக்கிறார்", "வரதட்சணை கொடுமை",
            "பாலியல் வன்கொடுமை",
            # Tanglish
            "manaiviya adikiraar", "purushan adikiraan", "varadatchanai kodumai",
            "adikkiraan", "adikkiraar", "adikraru",
            # Hindi / Hinglish
            "घरेलू हिंसा", "पति मारता", "मुझे रोज मारता", "रोज मारता", "मुझे मारता",
            "मुझे मारती", "रोज मारती", "मार रहा है", "मारपीट", "दहेज प्रताड़ना",
            "gharelu hinsa", "pati maarta", "pati mujhe roz maarta", "roz maarta",
            "mujhe maarta", "maarpeet",
        ]),
        "WOMEN_HELPLINE",
        "181 (Women Helpline) / 1091 / 112",
    ),
    (
        _boundary_pattern([
            "child abuse", "child labour", "child labor", "pocso", "beating child",
            "child trafficking", "minor abused",
            "குழந்தை தொழிலாளர்", "குழந்தை வன்கொடுமை",
            "kuzhandhai thozhilaalar", "kuzhandhai thozhilali",
            "बाल श्रम", "बच्चे के साथ",
        ]),
        "CHILD_HELPLINE",
        "1098 (Childline) / 112",
    ),
    (
        _boundary_pattern([
            "money stolen online", "bank account hacked", "account was hacked", "upi account was hacked", "upi fraud", "otp scam",
            "scammed right now", "money debited", "unauthorized transaction",
            "digital arrest", "sextortion", "cyber fraud emergency",
            "பணம் திருடப்பட்டது", "கணக்கு ஹேக்",
            "panam thiruditanga", "account hack", "panam pochu",
            "पैसे कट गए", "साइबर फ्रॉड", "ओटीपी स्कैम",
        ]),
        "CYBER_FRAUD_HELPLINE",
        "1930 (National Cybercrime Helpline) / cybercrime.gov.in",
    ),
]


def _build_tailored_message(alert_type: str, language: str) -> str:
    is_ta = language in ["ta", "ta-en", "tanglish"]
    if alert_type == "SUICIDE_HELPLINE":
        if is_ta:
            return (
                "⚠️ **நீங்கள் தனியாக இல்லை — உடனடி மனநல உதவி**\n\n"
                "தயவுசெய்து உடனே இலவச மற்றும் ரகசியமான ஆலோசனைக்கு அழைக்கவும்:\n"
                "- **Tele-MANAS (24x7 மனநல உதவி)**: **14416** அல்லது **104**\n"
                "- **உடனடி அவசர உதவி**: **112**\n\n"
                "நம்பிக்கையான நண்பர், குடும்பத்தினர் அல்லது மருத்துவரிடம் உடனே பேசுங்கள்."
            )
        return (
            "⚠️ **YOU ARE NOT ALONE — IMMEDIATE CRISIS SUPPORT**\n\n"
            "If you are having thoughts of self-harm or suicide, please reach out for free, confidential 24x7 support right now:\n"
            "- **Tele-MANAS (India 24x7 Mental Health Helpline)**: **14416** or **104**\n"
            "- **National Emergency**: **112**\n\n"
            "Please talk to a trusted friend, family member, or counselor immediately."
        )

    if alert_type == "CYBER_FRAUD_HELPLINE":
        if is_ta:
            return (
                "⚠️ **உடனடி சைபர் நிதி மோசடி நடவடிக்கை**\n\n"
                "பணம் இழப்பைத் தடுக்க உடனே செய்ய வேண்டியவை:\n"
                "- **தேசிய சைபர் கிரைம் உதவி எண்**: **1930** (24x7) | **அவசர உதவி**: **112**\n"
                "- **புகார் தளம்**: **cybercrime.gov.in**\n"
                "- உங்கள் வங்கி / UPI கணக்கை உடனே முடக்க (Freeze) வங்கியை அழைக்கவும்."
            )
        return (
            "⚠️ **IMMEDIATE CYBER FINANCIAL FRAUD PROTOCOL**\n\n"
            "Act immediately to freeze stolen funds:\n"
            "- **National Cybercrime Helpline**: **1930** (24x7) | **National Emergency**: **112**\n"
            "- **Official Reporting Portal**: **cybercrime.gov.in**\n"
            "- Contact your bank/UPI provider immediately to block cards and freeze unauthorized transactions."
        )

    if alert_type == "WOMEN_HELPLINE":
        return (
            "⚠️ **IMMEDIATE SAFETY & DOMESTIC VIOLENCE SUPPORT**\n\n"
            "If you are facing abuse or danger, please reach out immediately:\n"
            "- **Women in Distress Helpline**: **181** / **1091**\n"
            "- **National Emergency / Police**: **112** / **100**\n"
            "- **Free Legal Aid (NALSA/DLSA)**: **15100**\n\n"
            "ARAM provides informational guidance only and cannot dispatch emergency services."
        )

    if alert_type == "CHILD_HELPLINE":
        return (
            "⚠️ **IMMEDIATE CHILD PROTECTION SUPPORT**\n\n"
            "- **Childline India (24x7)**: **1098**\n"
            "- **National Emergency / Police**: **112** / **100**\n"
        )

    # POLICE_EMERGENCY
    return (
        "⚠️ **IMMEDIATE EMERGENCY PROTOCOL**\n\n"
        "If you or someone is in immediate physical danger, contact emergency services right now:\n"
        "- **National Emergency / Police**: **112** / **100**\n"
        "- **Women Helpline**: **181** / **1091**\n"
        "- **Tele-MANAS Mental Health**: **14416** / **104**\n"
        "- **Legal Aid Helpline**: **15100**\n\n"
        "ARAM is an informational platform and cannot dispatch emergency services."
    )


def check_emergency(text: str, language: str = "en") -> Optional[Dict[str, Any]]:
    if not text or not text.strip():
        return None
    normalized = text.replace("\u2019", "'").replace("\u2018", "'")
    for pattern, alert_type, contact in EMERGENCY_RULES:
        if pattern.search(normalized):
            # Suppress ambiguous "don't want to live" / "வாழ பிடிக்கவில்லை" phrases
            # strictly when they refer to housing/city relocation and have no explicit self-harm cue.
            if (
                alert_type == "SUICIDE_HELPLINE"
                and _AMBIGUOUS_LIVE_PHRASES.search(normalized)
                and _HOUSING_CITY_CONTEXT.search(normalized)
                and not _EXPLICIT_SELF_HARM.search(normalized)
            ):
                continue
            return {
                "is_emergency": True,
                "alert_type": alert_type,
                "contact": contact,
                "response": _build_tailored_message(alert_type, language),
            }
    return None
