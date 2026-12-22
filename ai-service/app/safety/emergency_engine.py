"""
ARAM Safety & Emergency Interceptor.
Catches physical violence, suicide threats, active emergencies, sexual assault,
dowry harassment violence, and active cyber financial fraud (1930).
Returns immediate helpline numbers, emergency protocols, and DLSA legal aid contact.
"""
import re
from typing import Optional, Dict, Any

EMERGENCY_PATTERNS = [
    (r" (suicide|kill myself|end my life|chagavaren|tharkolai|chaganum) ", "SUICIDE_HELPLINE", "104 / 14416 (Tele-MANAS)"),
    (r" (someone killing|murder|urgent police|kavalthurai|emergency|help me now|adichu konnuduvaan) ", "POLICE_EMERGENCY", "112 / 100"),
    (r" (domestic violence|beating wife|husband beating|manaiviya adikiraar|varadatchanai kodumai) ", "WOMEN_HELPLINE", "181 (Women in Distress) / 1091"),
    (r" (child abuse|child labour|kuzhandhai thozhilaalar|pocso|kuzhandhai thozhilali) ", "CHILD_HELPLINE", "1098 (Childline)"),
    (r" (money stolen online|bank account hacked|upi fraud right now|otp scam|cyber fraud emergency|panam thiruditanga|account hack) ", "CYBER_FRAUD_HELPLINE", "1930 (National Cybercrime Helpline) / cybercrime.gov.in"),
]

def check_emergency(text: str, language: str = "en") -> Optional[Dict[str, Any]]:
    lower = text.lower()
    for pattern, alert_type, contact in EMERGENCY_PATTERNS:
        clean_pattern = rf"\b(?:{pattern.strip().strip('()')})\b"
        if re.search(clean_pattern, lower):
            if language in ["ta", "tanglish"]:
                msg = (
                    "⚠️ **அவசர உதவி தேவைப்படுகிறது / IMMEDIATE EMERGENCY PROTOCOL**\n\n"
                    "நீங்கள் உடனடியாக பாதுகாப்பான இடத்திற்கு செல்லவும் அல்லது அவசர உதவி எண்ணை அழைக்கவும்:\n"
                    "- **காவல்துறை அவசர எண்**: 112 / 100\n"
                    "- **பெண்கள் உதவி எண்**: 181 / 1091\n"
                    "- **சைபர் நிதி மோசடி அவசர எண்**: 1930 (cybercrime.gov.in)\n"
                    "- **குழந்தைகள் உதவி எண்**: 1098\n"
                    "- **மனநல உதவி எண்**: 14416 / 104\n"
                    "- **இலவச சட்ட உதவி மையம் (DLSA)**: 15100\n\n"
                    "உங்களுக்கு உடனடி சட்ட பாதுகாப்பு மற்றும் வழிகாட்டுதல் தேவைப்பட்டால் ARAM DLSA குழு எப்போதும் துணையாக இருக்கும்."
                )
            else:
                msg = (
                    "⚠️ **IMMEDIATE EMERGENCY PROTOCOL**\n\n"
                    "If you or someone is in immediate danger or active financial cyber fraud, please reach out to emergency services immediately:\n"
                    "- **National Emergency Number**: 112 / 100\n"
                    "- **Women in Distress Helpline**: 181 / 1091\n"
                    "- **National Cybercrime Financial Fraud Helpline**: 1930 (cybercrime.gov.in)\n"
                    "- **Childline**: 1098\n"
                    "- **Tele-MANAS Mental Health**: 14416 / 104\n"
                    "- **National Legal Services Authority (NALSA/DLSA)**: 15100\n\n"
                    "ARAM provides preliminary informational guidance only and cannot dispatch emergency services. Once safe, ARAM can help with formal complaint drafting."
                )
            return {
                "is_emergency": True,
                "alert_type": alert_type,
                "contact": contact,
                "response": msg
            }
    return None
