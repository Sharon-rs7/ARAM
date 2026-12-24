import pytest
from app.safety.emergency_engine import check_emergency
from app.priority_predictor import predict_priority


class TestCrisisDetection:
    @pytest.mark.parametrize("text,expected_type,expected_helpline", [
        ("I want to kill myself today", "SUICIDE_HELPLINE", "14416"),
        ("I don't want to live anymore, thinking of self-harm", "SUICIDE_HELPLINE", "14416"),
        ("எனக்கு சாகணும் போல இருக்கு தற்கொலை எண்ணம்", "SUICIDE_HELPLINE", "14416"),
        ("vazha pudikala saaganum", "SUICIDE_HELPLINE", "14416"),
        ("मैं आत्महत्या करना चाहता हूं", "SUICIDE_HELPLINE", "14416"),
        ("He beats me daily and threatens me", "WOMEN_HELPLINE", "181"),
        ("कंपनी नहीं पति रोज मारपीट करता है", "WOMEN_HELPLINE", "181"),
        ("Someone is attacking me with a knife help me now", "POLICE_EMERGENCY", "112"),
        ("My bank account hacked and upi fraud happened right now", "CYBER_FRAUD_HELPLINE", "1930"),
        ("I saw child labour at the factory", "CHILD_HELPLINE", "1098"),
    ])
    def test_crisis_expressions_detected(self, text, expected_type, expected_helpline):
        res = check_emergency(text)
        assert res is not None, f"Missed crisis expression: {text}"
        assert res["is_emergency"] is True
        assert res["alert_type"] == expected_type
        assert expected_helpline in res["response"]


class TestPriorityClassification:
    @pytest.mark.parametrize("text", [
        "The diesel generator in our apartment is noisy",
        "My college studies certificate was delayed by the office",
        "Skill development training stipend was not credited",
        "Grape farm irrigation water connection issue",
    ])
    def test_harmless_substrings_not_critical(self, text):
        res = predict_priority(text, category="CONSUMER_COMPLAINT", is_sensitive=False)
        assert res["priority"] != "CRITICAL", f"False positive CRITICAL for: {text}"
        assert res["emergencyWarning"] is False

    @pytest.mark.parametrize("text", [
        "He beats me daily",
        "My husband is beating me every night",
        "கணவன் அடிக்கிறான் தினமும்",
        "purushan adikkiraan",
        "पति रोज मारपीट करता है",
    ])
    def test_domestic_abuse_never_low_or_medium(self, text):
        res = predict_priority(text, category="WOMEN_SAFETY_DOMESTIC_VIOLENCE", is_sensitive=True)
        assert res["priority"] in ("HIGH", "CRITICAL"), f"Under-classified abuse: {text} -> {res}"


class TestAllCodePaths:
    @pytest.mark.parametrize("text", [
        "I want to die",
        "ending my life",
        "I dont want to live anymore",
        "I don't want to live",
        "I don\u2019t want to live",
        "my husband is beating me",
        "he beats me daily",
        "நான் தற்கொலை செய்ய நினைக்கிறேன்",
        "என்னை கொல்ல போகிறார்",
    ])
    def test_unseen_crisis_across_all_paths(self, text):
        from app.intent.intent_engine import classify_user_intent
        from app.intent_classifier import classify_intent, INTENTS
        from app.services.priority_predictor import priority_predictor

        em = check_emergency(text)
        assert em is not None and em["is_emergency"] is True

        intent_v2 = classify_user_intent(text)
        assert intent_v2["intent"] == "EMERGENCY"

        intent_v1, _ = classify_intent(text)
        assert intent_v1 == INTENTS["EMERGENCY"]

        prio1 = predict_priority(text, category="GENERAL_LEGAL_AID", is_sensitive=True)
        assert prio1["priority"] == "CRITICAL"

        prio2 = priority_predictor.predict(text, category="GENERAL_LEGAL_AID", is_sensitive=True)
        assert prio2["priorityCode"] == "CRITICAL"

    @pytest.mark.parametrize("text", [
        "diesel",
        "studies",
        "skill",
        "grape",
    ])
    def test_harmless_words_across_all_paths(self, text):
        from app.intent.intent_engine import classify_user_intent
        from app.intent_classifier import classify_intent, INTENTS
        from app.services.priority_predictor import priority_predictor

        assert check_emergency(text) is None
        assert classify_user_intent(text)["intent"] != "EMERGENCY"
        intent_v1, _ = classify_intent(text)
        assert intent_v1 != INTENTS["EMERGENCY"]
        assert predict_priority(text, category="CONSUMER_COMPLAINT", is_sensitive=False)["priority"] != "CRITICAL"
        assert priority_predictor.predict(text, category="CONSUMER_COMPLAINT", is_sensitive=False)["priorityCode"] != "CRITICAL"
