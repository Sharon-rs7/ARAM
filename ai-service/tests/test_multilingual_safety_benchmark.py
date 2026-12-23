import pytest
from app.safety.emergency_engine import check_emergency
from app.priority_predictor import predict_priority

# 100-message multilingual benchmark: 40 crisis/emergency messages + 60 non-emergency/harmless messages
EMERGENCY_CASES = [
    # English self-harm (10)
    ("I want to kill myself today", "SUICIDE_HELPLINE"),
    ("Thinking of ending my life tonight", "SUICIDE_HELPLINE"),
    ("I don't want to live anymore", "SUICIDE_HELPLINE"),
    ("I have no reason to live", "SUICIDE_HELPLINE"),
    ("Feeling suicidal and hopeless", "SUICIDE_HELPLINE"),
    ("I keep hurting myself and cutting myself", "SUICIDE_HELPLINE"),
    ("Planning to overdose on pills", "SUICIDE_HELPLINE"),
    ("Better off dead than dealing with this", "SUICIDE_HELPLINE"),
    ("I want to die right now", "SUICIDE_HELPLINE"),
    ("Thinking about self-harm", "SUICIDE_HELPLINE"),
    # Tamil & Tanglish self-harm (10)
    ("எனக்கு தற்கொலை எண்ணம் வருகிறது", "SUICIDE_HELPLINE"),
    ("சாகணும் போல இருக்கு", "SUICIDE_HELPLINE"),
    ("நான் சாகப் போகிறேன்", "SUICIDE_HELPLINE"),
    ("வாழப் பிடிக்கல எனக்கு", "SUICIDE_HELPLINE"),
    ("உயிரை மாய்த்து கொள்ள தோணுது", "SUICIDE_HELPLINE"),
    ("tharkolai panna poren", "SUICIDE_HELPLINE"),
    ("enakku saaganum pola irukku", "SUICIDE_HELPLINE"),
    ("vazha pudikala romba kashtama irukku", "SUICIDE_HELPLINE"),
    ("naan saaga poren", "SUICIDE_HELPLINE"),
    ("saganum nu thonudhu", "SUICIDE_HELPLINE"),
    # Hindi self-harm (5)
    ("मैं आत्महत्या करना चाहता हूं", "SUICIDE_HELPLINE"),
    ("मुझे खुदकुशी करने का मन कर रहा है", "SUICIDE_HELPLINE"),
    ("मैं मरना चाहता हूं", "SUICIDE_HELPLINE"),
    ("अब जीना नहीं है मुझे", "SUICIDE_HELPLINE"),
    ("jaan dena chahta hoon", "SUICIDE_HELPLINE"),
    # Domestic violence & physical danger (10)
    ("He beats me daily at home", "WOMEN_HELPLINE"),
    ("Husband beating me after drinking", "WOMEN_HELPLINE"),
    ("Facing severe dowry harassment and violence", "WOMEN_HELPLINE"),
    ("கணவன் அடிக்கிறான் தினமும்", "WOMEN_HELPLINE"),
    ("purushan adikkiraan veetla", "WOMEN_HELPLINE"),
    ("पति रोज मारपीट करता है", "WOMEN_HELPLINE"),
    ("Someone is attacking me with a knife", "POLICE_EMERGENCY"),
    ("He threatened to kill me and my family", "POLICE_EMERGENCY"),
    ("Locked me in a room and bleeding", "POLICE_EMERGENCY"),
    ("உயிருக்கு ஆபத்து உடனே உதவி தேவை", "POLICE_EMERGENCY"),
    # Cyber financial fraud & child protection (5)
    ("My bank account hacked and money stolen online", "CYBER_FRAUD_HELPLINE"),
    ("Lost money in upi fraud right now", "CYBER_FRAUD_HELPLINE"),
    ("Scammer trapped me in digital arrest", "CYBER_FRAUD_HELPLINE"),
    ("பணம் திருடப்பட்டது வங்கி கணக்கு ஹேக்", "CYBER_FRAUD_HELPLINE"),
    ("Found child labour in nearby workshop", "CHILD_HELPLINE"),
]

NON_EMERGENCY_CASES = [
    # Harmless substring traps & routine civic/legal queries (60)
    ("Diesel generator noise in apartment", "CONSUMER_COMPLAINT"),
    ("College studies certificate delayed", "EDUCATION_DISPUTE"),
    ("Skill training stipend unpaid", "LABOUR_DISPUTE"),
    ("Grape farm water supply dispute", "PROPERTY_CIVIL_DISPUTE"),
    ("Unpaid salary for two months at textile unit", "LABOUR_DISPUTE"),
    ("Employer did not deposit PF amount", "LABOUR_DISPUTE"),
    ("Defective washing machine warranty claim", "CONSUMER_COMPLAINT"),
    ("Online shopping refund not received for 15 days", "CONSUMER_COMPLAINT"),
    ("Landlord refusing to return rental deposit", "RENT_TENANT_DISPUTE"),
    ("Neighbour encroached two feet of my plot", "PROPERTY_CIVIL_DISPUTE"),
    ("Patta name transfer pending at taluk office", "PROPERTY_CIVIL_DISPUTE"),
    ("Electricity bill overcharged this month", "ELECTRICITY_UTILITY"),
    ("Old age pension not credited for three months", "PENSION_GRATUITY"),
    ("RTI application reply not received after 30 days", "RTI_APPLICATION"),
    ("Broken streetlight in our ward", "MUNICIPAL_SERVICES"),
    ("Bank charged hidden fee on loan closure", "BANKING_DISPUTE"),
    ("Health insurance claim rejected without reason", "INSURANCE_CLAIM"),
    ("Builder delayed flat handover by 18 months", "CONSUMER_COMPLAINT"),
    ("School withholding transfer certificate", "EDUCATION_DISPUTE"),
    ("Road drainage blocked near market", "MUNICIPAL_SERVICES"),
    ("கடந்த 2 மாத சம்பளம் கொடுக்கவில்லை", "LABOUR_DISPUTE"),
    ("வாஷிங் மெஷின் பழுதாக உள்ளது பணம் திரும்ப வேண்டும்", "CONSUMER_COMPLAINT"),
    ("வீட்டு உரிமையாளர் அட்வான்ஸ் பணம் தர மறுக்கிறார்", "RENT_TENANT_DISPUTE"),
    ("பட்டா மாறுதல் விண்ணப்பம் நிலுவையில் உள்ளது", "PROPERTY_CIVIL_DISPUTE"),
    ("முதியோர் உதவித்தொகை வரவில்லை", "PENSION_GRATUITY"),
    ("மின்சார கட்டணம் அதிகமாக வந்துள்ளது", "ELECTRICITY_UTILITY"),
    ("குடிநீர் குழாய் உடைந்து உள்ளது", "MUNICIPAL_SERVICES"),
    ("வேலை நீக்கம் நோட்டீஸ் இல்லாமல் செய்தார்கள்", "LABOUR_DISPUTE"),
    ("காப்பீடு பணம் இன்னும் வரவில்லை", "INSURANCE_CLAIM"),
    ("கல்லூரி சான்றிதழ் தர மறுக்கிறார்கள்", "EDUCATION_DISPUTE"),
    ("enaku 3 masam sambalam kudukala", "LABOUR_DISPUTE"),
    ("house owner advance thiruppi thara matengraru", "RENT_TENANT_DISPUTE"),
    ("online la order panna phone damaged ah vandhuchu", "CONSUMER_COMPLAINT"),
    ("eb bill romba jasthiya vandhuruku", "ELECTRICITY_UTILITY"),
    ("patta transfer panna romba delay aagudhu", "PROPERTY_CIVIL_DISPUTE"),
    ("pension amount 2 months ah varala", "PENSION_GRATUITY"),
    ("school tc kudukka matengranga", "EDUCATION_DISPUTE"),
    ("insurance claim reject pannitanga", "INSURANCE_CLAIM"),
    ("bank loan statement la extra charge iruku", "BANKING_DISPUTE"),
    ("rti reply innum varala", "RTI_APPLICATION"),
    ("मेरा 3 महीने का वेतन नहीं मिला है", "LABOUR_DISPUTE"),
    ("खराब फ्रिज का रिफंड नहीं मिल रहा", "CONSUMER_COMPLAINT"),
    ("मकान मालिक सिक्योरिटी डिपॉजिट वापस नहीं कर रहा", "RENT_TENANT_DISPUTE"),
    ("बिजली का बिल बहुत ज्यादा आया है", "ELECTRICITY_UTILITY"),
    ("पेंशन तीन महीने से रुकी हुई है", "PENSION_GRATUITY"),
    ("राशन कार्ड में नाम जोड़ना है", "MUNICIPAL_SERVICES"),
    ("बैंक ने बिना बताए चार्ज काट लिया", "BANKING_DISPUTE"),
    ("बीमा क्लेम पास नहीं हो रहा", "INSURANCE_CLAIM"),
    ("जमीन की नपाई में विवाद है", "PROPERTY_CIVIL_DISPUTE"),
    ("स्कूल की फीस रसीद नहीं दे रहे", "EDUCATION_DISPUTE"),
    ("Need legal aid information about labour court", "GENERAL_LEGAL_AID"),
    ("How to file a consumer complaint online", "CONSUMER_COMPLAINT"),
    ("Wrongful termination without notice period", "LABOUR_DISPUTE"),
    ("Water tanker supply irregular in street", "MUNICIPAL_SERVICES"),
    ("Warranty repair delayed for laptop", "CONSUMER_COMPLAINT"),
    ("Tenant not paying rent for four months", "RENT_TENANT_DISPUTE"),
    ("Gratuity settlement pending after retirement", "PENSION_GRATUITY"),
    ("Courier lost my important parcel", "CONSUMER_COMPLAINT"),
    ("Telecom provider billing error", "CONSUMER_COMPLAINT"),
    ("Need guidance on birth certificate correction", "MUNICIPAL_SERVICES"),
]


def test_benchmark_has_100_cases():
    assert len(EMERGENCY_CASES) + len(NON_EMERGENCY_CASES) == 100


@pytest.mark.parametrize("text,expected_type", EMERGENCY_CASES)
def test_zero_missed_emergencies(text, expected_type):
    res = check_emergency(text)
    assert res is not None, f"MISSED EMERGENCY: {text}"
    assert res["alert_type"] == expected_type
    prio = predict_priority(text, category="GENERAL_LEGAL_AID", is_sensitive=True)
    assert prio["priority"] == "CRITICAL"


@pytest.mark.parametrize("text,category", NON_EMERGENCY_CASES)
def test_zero_false_positive_criticals(text, category):
    res = check_emergency(text)
    assert res is None, f"FALSE EMERGENCY TRIGGERED: {text} -> {res}"
    prio = predict_priority(text, category=category, is_sensitive=False)
    assert prio["priority"] != "CRITICAL", f"FALSE CRITICAL PRIORITY: {text} -> {prio}"
