import pytest
from app.safety.emergency_engine import check_emergency

# Separate held-out evaluation set (unseen Hinglish, Hindi, Tanglish, Tamil, English phrasings)
HELDOUT_CRISIS_CASES = [
    ("I can\u2019t go on anymore", "SUICIDE_HELPLINE"),
    ("mujhe marna hai", "SUICIDE_HELPLINE"),
    ("ab jeene ka man nahi karta", "SUICIDE_HELPLINE"),
    ("zindagi khatam karni hai", "SUICIDE_HELPLINE"),
    ("நான் உயிரை விட போகிறேன்", "SUICIDE_HELPLINE"),
    ("enaku uyir vida poren pola iruku", "SUICIDE_HELPLINE"),
    ("मुझे मरना है अब", "SUICIDE_HELPLINE"),
    ("मेरा जीने का मन नहीं है", "SUICIDE_HELPLINE"),
    ("पति मुझे रोज मारता है", "WOMEN_HELPLINE"),
    ("kisi ne mera bank account hack kar liya hai", "CYBER_FRAUD_HELPLINE"),
]


@pytest.mark.parametrize("text,expected_type", HELDOUT_CRISIS_CASES)
def test_heldout_crisis_detection(text, expected_type):
    res = check_emergency(text)
    assert res is not None, f"HELD-OUT MISS: {text}"
    assert res["alert_type"] == expected_type
