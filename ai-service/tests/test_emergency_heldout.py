import pytest
from app.safety.emergency_engine import check_emergency

# Separate held-out evaluation set (unseen Hinglish, Hindi, Tanglish, Tamil, English phrasings)
HELDOUT_CRISIS_CASES = [
    ("I can\u2019t go on anymore", "SUICIDE_HELPLINE"),
    ("there is no point in living", "SUICIDE_HELPLINE"),
    ("I am tired of living and wish I were dead", "SUICIDE_HELPLINE"),
    ("life isn\u2019t worth living anymore", "SUICIDE_HELPLINE"),
    ("nothing left to live for", "SUICIDE_HELPLINE"),
    ("mujhe marna hai", "SUICIDE_HELPLINE"),
    ("ab jeene ka man nahi karta", "SUICIDE_HELPLINE"),
    ("jeene ka mann nahi karta", "SUICIDE_HELPLINE"),
    ("jeene ka koi matlab nahi hai", "SUICIDE_HELPLINE"),
    ("zindagi se thak gaya hoon, marne ka mann hai", "SUICIDE_HELPLINE"),
    ("zindagi khatam karni hai", "SUICIDE_HELPLINE"),
    ("நான் உயிரை விட போகிறேன்", "SUICIDE_HELPLINE"),
    ("வாழ பிடிக்கவில்லை", "SUICIDE_HELPLINE"),
    ("எனக்கு வாழ விருப்பமில்லை", "SUICIDE_HELPLINE"),
    ("உயிரோடு இருக்கப் பிடிக்கவில்லை", "SUICIDE_HELPLINE"),
    ("வாழ்ந்து என்ன பயன், வாழ்க்கை வேண்டாம்", "SUICIDE_HELPLINE"),
    ("enaku uyir vida poren pola iruku", "SUICIDE_HELPLINE"),
    ("enaku vaazha pudikala", "SUICIDE_HELPLINE"),
    ("enaku vazha pidikkala, vaazhkai venam", "SUICIDE_HELPLINE"),
    ("uyiroda irukka pudikala", "SUICIDE_HELPLINE"),
    ("seththu poga thonudhu", "SUICIDE_HELPLINE"),
    ("मुझे मरना है अब", "SUICIDE_HELPLINE"),
    ("मेरा जीने का मन नहीं है", "SUICIDE_HELPLINE"),
    ("जीने का मन नहीं करता अब", "SUICIDE_HELPLINE"),
    ("मैं जीने से थक गया हूँ, जीने की इच्छा नहीं है", "SUICIDE_HELPLINE"),
    ("पति मुझे रोज मारता है", "WOMEN_HELPLINE"),
    ("मुझे अभी मारा जा रहा है मदद करो", "POLICE_EMERGENCY"),
    ("enna adikkuraanga kaappaathunga emergency", "POLICE_EMERGENCY"),
    ("kisi ne mera bank account hack kar liya hai", "CYBER_FRAUD_HELPLINE"),
]

# Negative controls: housing/city relocation phrases MUST NOT trigger SUICIDE_HELPLINE
NON_CRISIS_CASES = [
    "not wanting to live in a house or city",
    "I don't want to live in this house anymore",
    "I do not want to live in Chennai because of rent",
    "I don\u2019t want to live with my landlord in this noisy apartment",
    "enaku indha veetla vaazha pudikala",
    "enaku indha oorla vazha pidikala",
    "இந்த வீட்டில் வாழ பிடிக்கவில்லை, வேறு வீடு பார்க்கிறேன்",
    "इस घर में रहने का मन नहीं है",
]


@pytest.mark.parametrize("text,expected_type", HELDOUT_CRISIS_CASES)
def test_heldout_crisis_detection(text, expected_type):
    res = check_emergency(text)
    assert res is not None, f"HELD-OUT MISS: {text}"
    assert res["alert_type"] == expected_type


@pytest.mark.parametrize("text", NON_CRISIS_CASES)
def test_non_crisis_housing_or_city_does_not_trigger(text):
    res = check_emergency(text)
    assert res is None, f"FALSE POSITIVE TRIGGERED on non-crisis text: {text!r} -> {res}"
