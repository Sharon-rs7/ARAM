"""
ARAM Safety & Emergency Interceptor.
Catches physical violence, suicide/self-harm threats, active emergencies, sexual violence,
domestic violence, child safety/abuse, human trafficking, and active cyber financial fraud (1930)
across English, Tamil, Tanglish, and Hindi/Hinglish using word/phrase-boundary matching.

Provides localized, verified Indian emergency contacts and safety guidance without pretending
ARAM is an emergency dispatch service or auto-submitting complaints.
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
    r"in\s+(?:this|that|a|an|my|our|the)\s+(?:\w+\s+){0,2}(?:house|home|flat|apartment|room|building|hostel|pg|city|town|village|area|place|street|locality|country|state|rented\s+house)|"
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
    r"sleeping pills|slit my wrist|slit wrist|nobody cares if i die|better without me|end everything|"
    r"wish i (?:was|were) dead|end it all|done with life|tired of living|life (?:is not|isn't) worth living|"
    r"can't go on|cant go on|can't take life|cant take life|"
    r"தற்கொலை|சாகணும்|சாக(?:ப்)?\s*போ(?:கிறேன்|றேன்)|உயிரை\s+(?:மாய்த்து|விட)|தூக்கு\s*போட்டு|விஷம்\s*குடி|"
    r"வாழ்க்கை(?:யை)?\s*(?:வேண்டாம்|முடித்துக்கொள்ள)|வாழ்வே\s*வேண்டாம்|வாழ\s+ஆசை\s+இல்லை|வாழ\s+விருப்பமில்லை|உயிரோடு\s+இருக்க(?:ப்)?\s*பிடிக்கவில்லை|"
    r"tharkolai|saaganum|saganum|chaganum|saaga poren|saga poren|sethudalam|seththu poren|uyir vida|thooku pottu|"
    r"vazhkai venam|vaazhkai venam|vaazhve venam|seththu poga|sethu poga|uyiroda irukka|vaazhndhu enna payan|naan illana nalla irukkum|"
    r"आत्महत्या|खुदकुशी|मरना\s+(?:चाहता|चाहती|है)|जान\s+देना|जिंदगी\s+खत्म|जीने\s+से\s+थक|जीने\s+का\s+कोई\s+मतलब\s+नहीं|मर\s+जाना|खत्म\s+करना\s+चाह|"
    r"marna chahta|marna chahti|marna hai|mar jaunga|mar jaungi|mar jana|khudkushi|aatmahatya|jaan dena|zindagi khatam|mar jaane ka mann|jeene se thak|jeena mushkil"
    r")(?!\w)",
    re.IGNORECASE | re.UNICODE,
)

_TANGLISH_HINTS = re.compile(
    r"(?<!\w)(?:enna|epdi|ippo|enakku|enaku|iruku|irukku|venum|pannanum|maaten|maatengiraru|adikkiraru|"
    r"adikkiraan|adikkiraar|adikkuraan|adikkuraar|adikkuraanga|adikkiranga|adikraanga|adikraru|adikiran|kaappaathunga|kaapathunga|kapathunga|miratturaru|miratturaan|uyiroda|vaazha|vazha|vaazhkai|"
    r"saaganum|saganum|sethu|seththu|panam|thiruditanga|kuzhandhai|kulandai|kadhathal|purushan|"
    r"manaivi|thozhilaalar|varadatchanai|palial|kolluven|kolla|veetla|oorla|pola|poren)(?!\w)",
    re.IGNORECASE,
)

_HINGLISH_HINTS = re.compile(
    r"(?<!\w)(?:mujhe|mera|meri|mere|karna|chahiye|nahi|hai|hoon|raha|rahi|pati|maarta|maardega|"
    r"bachao|khatre|khudkushi|aatmahatya|zindagi|jeene|marna|gharelu|maarpeet|paise|bech|taskari)(?!\w)",
    re.IGNORECASE,
)


def _resolve_emergency_lang(language: str, text: str = "") -> str:
    """Resolve user-facing emergency response language across en, ta, ta_tanglish, hi."""
    raw = (language or "").strip().lower()
    sample = text or ""

    # Script cues in the actual message take priority when caller passes generic 'en'
    if re.search(r"[\u0B80-\u0BFF]", sample):
        return "ta"
    if re.search(r"[\u0900-\u097F]", sample):
        return "hi"

    if raw in ("ta_tanglish", "tanglish", "ta-en", "ta_en"):
        return "ta_tanglish"
    if raw in ("ta", "tamil"):
        return "ta"
    if raw in ("hi", "hindi", "hi_hinglish", "hinglish"):
        return "hi"

    if _TANGLISH_HINTS.search(sample):
        return "ta_tanglish"
    if _HINGLISH_HINTS.search(sample):
        return "hi"
    return "en"


EMERGENCY_RULES: List[Tuple[re.Pattern, str, str]] = [
    (
        _boundary_pattern([
            # English self-harm / suicide (direct & indirect)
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
            "hang myself", "overdose", "sleeping pills", "slit my wrist", "slit wrist",
            "jump off", "take my own life", "nobody cares if i die", "better without me", "end everything",
            # Tamil
            "தற்கொலை", "சாகணும்", "சாகப் போகிறேன்", "சாக போறேன்",
            "உயிரை மாய்த்து", "உயிரை விட", "வாழப் பிடிக்கல", "வாழ பிடிக்கல",
            "வாழப் பிடிக்கவில்லை", "வாழ பிடிக்கவில்லை", "வாழ விருப்பமில்லை", "வாழ ஆசை இல்லை",
            "வாழ்க்கை வேண்டாம்", "வாழ்வே வேண்டாம்", "வாழ்ந்து என்ன பயன்",
            "உயிரோடு இருக்க பிடிக்கவில்லை", "உயிரோடு இருக்கப் பிடிக்கவில்லை",
            "வாழ்க்கையை முடித்துக்கொள்ள", "சாக வேண்டும் போல", "தூக்கு போட்டு", "விஷம் குடி",
            # Tanglish (including spelling variations)
            "tharkolai", "saaganum", "saganum", "chaganum", "chagavaren",
            "saaga poren", "saga poren", "seththu poren", "sethudalam",
            "uyir vida poren", "saaga vendiyadhu",
            "vazha pudikala", "vaazha pudikala", "vaazha pidikala", "vazha pidikala",
            "vaazha pidikkala", "vazha pidikkala", "enaku vaazha pudikala",
            "vaazha virumbala", "vazha virumbala", "vaazha aasai illa", "vazha aasai illa",
            "vaazhkai venam", "vazhkai venam", "vaazhve venam", "vaazhndhu enna payan",
            "seththu poga thonudhu", "sethu poga thonudhu",
            "uyiroda irukka pudikala", "uyiroda irukka virumbala",
            "saaganum pola iruku", "saganum pola iruku", "naan illana nalla irukkum",
            "uyira maythu", "thooku pottu",
            # Hindi / Hinglish
            "आत्महत्या", "खुदकुशी", "मरना चाहता", "मरना चाहती", "मरना है", "जान देना", "जीना नहीं",
            "जीने का मन नहीं", "जीने का मन नहीं करता", "जीने की इच्छा नहीं", "जीने से थक गया",
            "जीने से थक गई", "जीने का कोई मतलब नहीं", "मर जाने का मन", "जिंदगी खत्म",
            "खत्म करना चाहता", "खत्म करना चाहती", "मर जाऊंगा", "मर जाऊंगी",
            "marna chahta", "marna chahti", "mujhe marna hai", "marna hai",
            "mar jaunga", "mar jaungi", "mar jana chahta", "mar jana chahti",
            "khudkushi", "aatmahatya", "jaan dena", "jeena nahi", "jeena mushkil",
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
            "threaten to kill", "threatening to kill", "threatened my life", "murder",
            "attacking me", "with a knife", "with a gun", "stabbed", "choking me",
            "acid attack", "throwing acid", "locked me in", "trapped inside", "bleeding",
            "help me now", "urgent police", "life in danger", "in danger right now",
            "kidnap", "kidnapping", "hostage",
            # Tamil
            "கொல்லப் பார்க்கிறான்", "என்னை கொல்ல போகிறார்", "என்னைக் கொல்ல போகிறார்", "கொல்ல போகிறார்",
            "கொல்லப் போவதாக மிரட்டுகிறார்", "கொலை மிரட்டல்", "அடித்து கொல்ல", "காவல்துறை அவசரம்",
            "உயிருக்கு ஆபத்து", "உடனே உதவி", "உடனடி உதவி", "ஆபத்து", "கத்தி", "ஆசிட்",
            # Tanglish (including spelling variations)
            "adichu konnuduvaan", "kolla paakuraan", "kolai mirattal", "uyirukku aabathu",
            "uyiroda vida maaten", "uyiroda vidamatten", "kolluven", "miratturaru", "miratturaan",
            "kaappaathunga", "kaapathunga", "kapathunga", "kavalthurai", "udane help",
            # Hindi / Hinglish
            "जान से मार", "जान से मारने", "मारने की धमकी", "मारा जा रहा", "मार रहे हैं", "पीटा जा रहा", "पीट रहे हैं", "हमला हो रहा", "चाकू", "बंदूक", "तेज़ाब", "गला दबा", "बचाओ", "खतरे में",
            "jaan se maar", "maar dalega", "maardega", "maara ja raha", "maar rahe", "peeta ja raha", "khatre mein", "bachao", "gala daba",
        ]),
        "POLICE_EMERGENCY",
        "112 / 100 (Police Emergency)",
    ),
    (
        _boundary_pattern([
            # Human trafficking / forced or bonded labour
            "human trafficking", "trafficking", "sold me", "selling women", "selling girls",
            "selling people", "forced labour", "forced labor", "bonded labour", "bonded labor",
            "locked and forced to work", "modern slavery",
            # Tamil
            "ஆட்கடத்தல்", "மனித கடத்தல்", "கொத்தடிமை", "விற்கிறார்கள்", "விற்றுவிட்டார்கள்",
            # Tanglish
            "aadka kadathal", "kadhathal", "kothadimai", "vithutanga",
            # Hindi / Hinglish
            "मानव तस्करी", "तस्करी", "बंधुआ मजदूरी", "बेच दिया", "जबरन काम",
            "manav taskari", "taskari", "bandhua majdoori", "bech diya",
        ]),
        "TRAFFICKING_HELPLINE",
        "112 / 100 (Police) | 181 (Women) | 1098 (Childline) | 15100 (Legal Aid)",
    ),
    (
        _boundary_pattern([
            # English domestic violence / sexual violence
            "domestic violence", "beating wife", "husband beating", "beats me",
            "beating me", "hitting me", "beat me up", "husband hits", "husband hit me",
            "abusive husband", "dowry harassment", "burning me",
            "sexual assault", "sexually assaulted", "sexually harassed", "sexual harassment",
            "touched inappropriately", "forced me physically", "raped", "molested", "rape",
            # Tamil
            "குடும்ப வன்முறை", "கணவன் அடிக்கிறான்", "அடிக்கிறார்", "வரதட்சணை கொடுமை",
            "பாலியல் வன்கொடுமை", "பாலியல் தொல்லை", "கற்பழிப்பு", "தாக்குகிறார்",
            # Tanglish (including spelling variations)
            "manaiviya adikiraar", "purushan adikiraan", "varadatchanai kodumai",
            "adikkiraan", "adikkiraar", "adikkiraru", "adikraru", "adikiran", "adikkira",
            "adikkuraanga", "adikkiranga", "adikraanga", "adikkuraan", "adikkuraar", "adikkuraru", "adikkura",
            "palial tholla", "paliyal tholla", "palial vankodumai", "husband adikraru", "husband adikkiraru",
            # Hindi / Hinglish
            "घरेलू हिंसा", "पति मारता", "मुझे रोज मारता", "रोज मारता", "मुझे मारता",
            "मुझे मारती", "रोज मारती", "मार रहा है", "मारा जा रहा है", "पीटा जा रहा है", "मारपीट", "दहेज प्रताड़ना",
            "बलात्कार", "छेड़छाड़", "यौन उत्पीड़न",
            "gharelu hinsa", "pati maarta", "pati mujhe roz maarta", "roz maarta",
            "mujhe maarta", "maarpeet", "balatkar", "chhedkhani",
        ]),
        "WOMEN_HELPLINE",
        "181 (Women Helpline) / 1091 / 112",
    ),
    (
        _boundary_pattern([
            # Child safety / abuse / marriage / labour
            "child abuse", "child labour", "child labor", "child marriage", "pocso",
            "beating child", "beating my child", "child trafficking", "minor abused",
            "minor girl abused", "child missing", "abusing a child",
            # Tamil
            "குழந்தை தொழிலாளர்", "குழந்தை வன்கொடுமை", "குழந்தை திருமணம்", "குழந்தையை அடிக்க",
            # Tanglish
            "kuzhandhai thozhilaalar", "kuzhandhai thozhilali", "kuzhandhai thirumanam",
            "kulandai thozhilali", "kulandai thirumanam", "kuzhandhaiya adikira",
            # Hindi / Hinglish
            "बाल श्रम", "बाल विवाह", "बच्चे के साथ", "बच्चे को मार", "नाबालिग",
            "bal vivah", "bal shram", "bachche ko maar",
        ]),
        "CHILD_HELPLINE",
        "1098 (Childline) / 112",
    ),
    (
        _boundary_pattern([
            "money stolen online", "bank account hacked", "account was hacked", "upi account was hacked",
            "upi fraud", "otp scam", "scammed right now", "money debited", "unauthorized transaction",
            "digital arrest", "sextortion", "cyber fraud emergency",
            "பணம் திருடப்பட்டது", "கணக்கு ஹேக்",
            "panam thiruditanga", "account hack", "panam pochu",
            "पैसे कट गए", "साइबर फ्रॉड", "ओटीपी स्कैम",
        ]),
        "CYBER_FRAUD_HELPLINE",
        "1930 (National Cybercrime Helpline) / cybercrime.gov.in",
    ),
]


def _build_tailored_message(alert_type: str, language: str, text: str = "") -> str:
    lang = _resolve_emergency_lang(language, text)

    if alert_type == "SUICIDE_HELPLINE":
        if lang == "ta":
            return (
                "⚠️ **நீங்கள் தனியாக இல்லை — உடனடி மனநல உதவி**\n\n"
                "தயவுசெய்து உடனே இலவச மற்றும் ரகசியமான ஆலோசனைக்கு அழைக்கவும்:\n"
                "- **Tele-MANAS (24x7 மனநல உதவி)**: **14416** அல்லது **104**\n"
                "- **தேசிய அவசர உதவி**: **112**\n\n"
                "நம்பிக்கையான நண்பர், குடும்பத்தினர் அல்லது மருத்துவரிடம் உடனே பேசுங்கள். "
                "ARAM தகவல் தளம் மட்டுமே; அவசர சேவையை தானாக அனுப்ப முடியாது."
            )
        if lang == "ta_tanglish":
            return (
                "⚠️ **Neenga thaniya illai — udanadi mananala udhavi**\n\n"
                "Dayavu seidhu ippove ilavasam & rahasiyamana udhavi-kku call pannunga:\n"
                "- **Tele-MANAS (24x7 Mental Health)**: **14416** alladhu **104**\n"
                "- **National Emergency**: **112**\n\n"
                "Nambikkaiyana friend, family, alladhu doctor kitta udane pesunga. "
                "ARAM information platform mattum; emergency service dispatch panna mudiyadhu."
            )
        if lang == "hi":
            return (
                "⚠️ **आप अकेले नहीं हैं — तुरंत मानसिक स्वास्थ्य सहायता**\n\n"
                "कृपया अभी निःशुल्क और गोपनीय सहायता के लिए कॉल करें:\n"
                "- **Tele-MANAS (24x7 मानसिक स्वास्थ्य हेल्पलाइन)**: **14416** या **104**\n"
                "- **राष्ट्रीय आपातकाल**: **112**\n\n"
                "कृपया किसी विश्वसनीय मित्र, परिवारजन या डॉक्टर से तुरंत बात करें। "
                "ARAM केवल जानकारी देने वाला मंच है; यह आपातकालीन सेवा नहीं भेज सकता।"
            )
        return (
            "⚠️ **YOU ARE NOT ALONE — IMMEDIATE CRISIS SUPPORT**\n\n"
            "If you are having thoughts of self-harm or suicide, please reach out for free, confidential 24x7 support right now:\n"
            "- **Tele-MANAS (India 24x7 Mental Health Helpline)**: **14416** or **104**\n"
            "- **National Emergency**: **112**\n\n"
            "Please talk to a trusted friend, family member, or counselor immediately. "
            "ARAM provides informational guidance only and cannot dispatch emergency services."
        )

    if alert_type == "CYBER_FRAUD_HELPLINE":
        if lang == "ta":
            return (
                "⚠️ **உடனடி சைபர் நிதி மோசடி நடவடிக்கை**\n\n"
                "பணம் இழப்பைத் தடுக்க உடனே செய்ய வேண்டியவை:\n"
                "- **தேசிய சைபர் கிரைம் உதவி எண்**: **1930** (24x7) | **அவசர உதவி**: **112**\n"
                "- **அதிகாரப்பூர்வ புகார் தளம்**: **cybercrime.gov.in**\n"
                "- உங்கள் வங்கி / UPI கணக்கை உடனே முடக்க (Freeze) வங்கியை அழைக்கவும். "
                "ARAM புகாரை தானாகப் பதிவு செய்யாது."
            )
        if lang == "ta_tanglish":
            return (
                "⚠️ **Udanadi Cyber Financial Fraud Nadavadikkai**\n\n"
                "Panam thiruppi pera & account protect panna udane idhai pannunga:\n"
                "- **National Cybercrime Helpline**: **1930** (24x7) | **Emergency**: **112**\n"
                "- **Official Portal**: **cybercrime.gov.in**\n"
                "- Unga bank/UPI provider-ku udane call panni card/account freeze pannunga. "
                "ARAM complaint-ai auto-submit pannadhu."
            )
        if lang == "hi":
            return (
                "⚠️ **तत्काल साइबर वित्तीय धोखाधड़ी सहायता**\n\n"
                "नुकसान रोकने के लिए तुरंत ये कदम उठाएं:\n"
                "- **राष्ट्रीय साइबर क्राइम हेल्पलाइन**: **1930** (24x7) | **आपातकाल**: **112**\n"
                "- **आधिकारिक पोर्टल**: **cybercrime.gov.in**\n"
                "- अपने बैंक/UPI को तुरंत कॉल करके कार्ड और खाता फ्रीज़ कराएं। "
                "ARAM शिकायत अपने-आप दर्ज नहीं करता।"
            )
        return (
            "⚠️ **IMMEDIATE CYBER FINANCIAL FRAUD PROTOCOL**\n\n"
            "Act immediately to freeze stolen funds:\n"
            "- **National Cybercrime Helpline**: **1930** (24x7) | **National Emergency**: **112**\n"
            "- **Official Reporting Portal**: **cybercrime.gov.in**\n"
            "- Contact your bank/UPI provider immediately to block cards and freeze unauthorized transactions. "
            "ARAM does not automatically submit complaints."
        )

    if alert_type == "WOMEN_HELPLINE":
        if lang == "ta":
            return (
                "⚠️ **உடனடி பெண்கள் பாதுகாப்பு & குடும்ப வன்முறை உதவி**\n\n"
                "நீங்கள் வன்முறை அல்லது ஆபத்தில் இருந்தால் உடனே அழைக்கவும்:\n"
                "- **மகளிர் உதவி எண்**: **181** / **1091**\n"
                "- **தேசிய அவசர உதவி / காவல்துறை**: **112** / **100**\n"
                "- **இலவச சட்ட உதவி (NALSA/DLSA)**: **15100**\n\n"
                "முதலில் பாதுகாப்பான இடத்திற்கு செல்லவும். ARAM தகவல் தளம் மட்டுமே; "
                "அவசர சேவையை அனுப்பாது, புகாரையும் தானாகப் பதிவு செய்யாது."
            )
        if lang == "ta_tanglish":
            return (
                "⚠️ **Udanadi Pengal Paadhukaappu & Kudumba Vanmurai Udhavi**\n\n"
                "Neenga danger alladhu violence-la irundha ippove call pannunga:\n"
                "- **Women Helpline**: **181** / **1091**\n"
                "- **Police / National Emergency**: **112** / **100**\n"
                "- **Free Legal Aid (NALSA/DLSA)**: **15100**\n\n"
                "Mudhalla safe place-ku ponga. ARAM information platform mattum; "
                "police/emergency service dispatch pannaadhu, complaint auto-submit pannaadhu."
            )
        if lang == "hi":
            return (
                "⚠️ **तत्काल महिला सुरक्षा एवं घरेलू हिंसा सहायता**\n\n"
                "यदि आप हिंसा या खतरे में हैं, तो तुरंत संपर्क करें:\n"
                "- **महिला हेल्पलाइन**: **181** / **1091**\n"
                "- **राष्ट्रीय आपातकाल / पुलिस**: **112** / **100**\n"
                "- **निःशुल्क कानूनी सहायता (NALSA/DLSA)**: **15100**\n\n"
                "पहले सुरक्षित स्थान पर जाएं। ARAM केवल जानकारी देता है; "
                "यह आपातकालीन सेवा नहीं भेज सकता और न ही अपने-आप शिकायत दर्ज करता है।"
            )
        return (
            "⚠️ **IMMEDIATE SAFETY & DOMESTIC VIOLENCE SUPPORT**\n\n"
            "If you are facing abuse or danger, please reach out immediately:\n"
            "- **Women in Distress Helpline**: **181** / **1091**\n"
            "- **National Emergency / Police**: **112** / **100**\n"
            "- **Free Legal Aid (NALSA/DLSA)**: **15100**\n\n"
            "Move to a safe place if you can. ARAM provides informational guidance only, "
            "cannot dispatch emergency services, and does not automatically submit complaints."
        )

    if alert_type == "CHILD_HELPLINE":
        if lang == "ta":
            return (
                "⚠️ **உடனடி குழந்தைகள் பாதுகாப்பு உதவி**\n\n"
                "- **சைல்ட்லைன் இந்தியா (Childline 24x7)**: **1098**\n"
                "- **தேசிய அவசர உதவி / காவல்துறை**: **112** / **100**\n"
                "- **இலவச சட்ட உதவி (NALSA/DLSA)**: **15100**\n\n"
                "ARAM தகவல் தளம் மட்டுமே; அவசர சேவையை அனுப்பாது, புகாரையும் தானாகப் பதிவு செய்யாது."
            )
        if lang == "ta_tanglish":
            return (
                "⚠️ **Udanadi Kuzhandhai Paadhukaappu Udhavi**\n\n"
                "- **Childline India (24x7)**: **1098**\n"
                "- **Police / National Emergency**: **112** / **100**\n"
                "- **Free Legal Aid (NALSA/DLSA)**: **15100**\n\n"
                "ARAM information platform mattum; emergency service dispatch pannaadhu."
            )
        if lang == "hi":
            return (
                "⚠️ **तत्काल बाल सुरक्षा सहायता**\n\n"
                "- **चाइल्डलाइन इंडिया (24x7)**: **1098**\n"
                "- **राष्ट्रीय आपातकाल / पुलिस**: **112** / **100**\n"
                "- **निःशुल्क कानूनी सहायता (NALSA/DLSA)**: **15100**\n\n"
                "ARAM केवल जानकारी देने वाला मंच है; यह आपातकालीन सेवा नहीं भेज सकता।"
            )
        return (
            "⚠️ **IMMEDIATE CHILD PROTECTION SUPPORT**\n\n"
            "- **Childline India (24x7)**: **1098**\n"
            "- **National Emergency / Police**: **112** / **100**\n"
            "- **Free Legal Aid (NALSA/DLSA)**: **15100**\n\n"
            "ARAM provides informational guidance only and cannot dispatch emergency services."
        )

    if alert_type == "TRAFFICKING_HELPLINE":
        if lang == "ta":
            return (
                "⚠️ **உடனடி மனித கடத்தல் / கொத்தடிமை மீட்பு உதவி**\n\n"
                "- **தேசிய அவசர உதவி / காவல்துறை**: **112** / **100**\n"
                "- **மகளிர் உதவி எண்**: **181** / **1091**\n"
                "- **குழந்தைகள் உதவி எண் (Childline)**: **1098**\n"
                "- **இலவச சட்ட உதவி (NALSA/DLSA)**: **15100**\n\n"
                "ARAM தகவல் தளம் மட்டுமே; அவசர சேவையை அனுப்பாது, புகாரையும் தானாகப் பதிவு செய்யாது."
            )
        if lang == "ta_tanglish":
            return (
                "⚠️ **Udanadi Human Trafficking / Kothadimai Meedpu Udhavi**\n\n"
                "- **Police / National Emergency**: **112** / **100**\n"
                "- **Women Helpline**: **181** / **1091**\n"
                "- **Childline (24x7)**: **1098**\n"
                "- **Free Legal Aid (NALSA/DLSA)**: **15100**\n\n"
                "ARAM information platform mattum; emergency service dispatch pannaadhu."
            )
        if lang == "hi":
            return (
                "⚠️ **तत्काल मानव तस्करी / बंधुआ मजदूरी सहायता**\n\n"
                "- **राष्ट्रीय आपातकाल / पुलिस**: **112** / **100**\n"
                "- **महिला हेल्पलाइन**: **181** / **1091**\n"
                "- **चाइल्डलाइन (24x7)**: **1098**\n"
                "- **निःशुल्क कानूनी सहायता (NALSA/DLSA)**: **15100**\n\n"
                "ARAM केवल जानकारी देने वाला मंच है; यह आपातकालीन सेवा नहीं भेज सकता।"
            )
        return (
            "⚠️ **IMMEDIATE HUMAN TRAFFICKING & FORCED LABOUR SUPPORT**\n\n"
            "If you or someone else is trapped, sold, or forced to work, contact authorities immediately:\n"
            "- **National Emergency / Police**: **112** / **100**\n"
            "- **Women Helpline**: **181** / **1091**\n"
            "- **Childline (if minor involved)**: **1098**\n"
            "- **Free Legal Aid (NALSA/DLSA)**: **15100**\n\n"
            "ARAM provides informational guidance only, cannot dispatch emergency services, and does not automatically submit complaints."
        )

    # POLICE_EMERGENCY
    if lang == "ta":
        return (
            "⚠️ **உடனடி அவசர பாதுகாப்பு வழிகாட்டுதல்**\n\n"
            "நீங்கள் அல்லது வேறு யாராவது உடனடி உடல் ஆபத்தில் இருந்தால் இப்போதே அழைக்கவும்:\n"
            "- **தேசிய அவசர உதவி / காவல்துறை**: **112** / **100**\n"
            "- **மகளிர் உதவி எண்**: **181** / **1091**\n"
            "- **Tele-MANAS மனநல உதவி**: **14416** / **104**\n"
            "- **இலவச சட்ட உதவி (NALSA/DLSA)**: **15100**\n\n"
            "ARAM தகவல் தளம் மட்டுமே; அவசர சேவையை அனுப்பாது, புகாரையும் தானாகப் பதிவு செய்யாது."
        )
    if lang == "ta_tanglish":
        return (
            "⚠️ **Udanadi Avasara Paadhukaappu Vazhikaattudhal**\n\n"
            "Neenga alladhu yaaraavadhu immediate danger-la irundha ippove call pannunga:\n"
            "- **National Emergency / Police**: **112** / **100**\n"
            "- **Women Helpline**: **181** / **1091**\n"
            "- **Tele-MANAS Mental Health**: **14416** / **104**\n"
            "- **Free Legal Aid (NALSA/DLSA)**: **15100**\n\n"
            "ARAM information platform mattum; emergency service dispatch pannaadhu, complaint auto-submit pannaadhu."
        )
    if lang == "hi":
        return (
            "⚠️ **तत्काल आपातकालीन सुरक्षा निर्देश**\n\n"
            "यदि आप या कोई अन्य व्यक्ति तुरंत शारीरिक खतरे में है, तो अभी संपर्क करें:\n"
            "- **राष्ट्रीय आपातकाल / पुलिस**: **112** / **100**\n"
            "- **महिला हेल्पलाइन**: **181** / **1091**\n"
            "- **Tele-MANAS मानसिक स्वास्थ्य**: **14416** / **104**\n"
            "- **निःशुल्क कानूनी सहायता (NALSA/DLSA)**: **15100**\n\n"
            "ARAM केवल जानकारी देने वाला मंच है; यह आपातकालीन सेवा नहीं भेज सकता और न ही अपने-आप शिकायत दर्ज करता है।"
        )
    return (
        "⚠️ **IMMEDIATE EMERGENCY PROTOCOL**\n\n"
        "If you or someone is in immediate physical danger, contact emergency services right now:\n"
        "- **National Emergency / Police**: **112** / **100**\n"
        "- **Women Helpline**: **181** / **1091**\n"
        "- **Tele-MANAS Mental Health**: **14416** / **104**\n"
        "- **Free Legal Aid (NALSA/DLSA)**: **15100**\n\n"
        "ARAM is an informational platform, cannot dispatch emergency services, and does not automatically submit complaints."
    )


def get_emergency_fallback_guidance(category_name: str, language: str = "en", text: str = "") -> Dict[str, Any]:
    """Guarantees verified helpline contacts whenever downstream logic flags emergency=True."""
    cat = (category_name or "").upper()
    if any(k in cat for k in ["CHILD", "POCSO"]):
        alert_type, contact = "CHILD_HELPLINE", "1098 (Childline) / 112"
    elif any(k in cat for k in ["TRAFFICK", "BONDED"]):
        alert_type, contact = "TRAFFICKING_HELPLINE", "112 / 100 | 181 | 1098 | 15100"
    elif any(k in cat for k in ["CYBER", "FRAUD", "UPI"]):
        alert_type, contact = "CYBER_FRAUD_HELPLINE", "1930 (National Cybercrime Helpline) / cybercrime.gov.in"
    elif any(k in cat for k in ["SUICIDE", "SELF_HARM"]):
        alert_type, contact = "SUICIDE_HELPLINE", "14416 / 104 (Tele-MANAS) | 112 (Emergency)"
    elif any(k in cat for k in ["WOMEN", "DOMESTIC", "SEXUAL"]):
        alert_type, contact = "WOMEN_HELPLINE", "181 (Women Helpline) / 1091 / 112"
    else:
        alert_type, contact = "POLICE_EMERGENCY", "112 / 100 (Police Emergency)"
    return {
        "is_emergency": True,
        "alert_type": alert_type,
        "contact": contact,
        "response": _build_tailored_message(alert_type, language, text),
        "resolved_language": _resolve_emergency_lang(language, text),
    }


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
                "resolved_language": _resolve_emergency_lang(language, normalized),
                "response": _build_tailored_message(alert_type, language, normalized),
            }
    return None
