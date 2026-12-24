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


EXTRA_MULTILINGUAL_CASES = [
    # Additional 100+ English, Tamil, Tanglish, Hindi realistic messages (total > 200)
    ("Unpaid overtime wages for 6 months", "LABOUR_DISPUTE", False),
    ("Employer withheld experience certificate", "LABOUR_DISPUTE", False),
    ("Wrongful salary deduction without explanation", "LABOUR_DISPUTE", False),
    ("Factory safety gear not provided", "LABOUR_DISPUTE", False),
    ("PF withdrawal rejected due to employer mismatch", "LABOUR_DISPUTE", False),
    ("ESI card not issued despite deductions", "LABOUR_DISPUTE", False),
    ("Maternity benefit denied by private firm", "LABOUR_DISPUTE", False),
    ("Bonus not paid for festival season", "LABOUR_DISPUTE", False),
    ("Contract worker terminated abruptly", "LABOUR_DISPUTE", False),
    ("Minimum wage not paid to security guard", "LABOUR_DISPUTE", False),
    ("E-commerce site delivered wrong item and blocked return", "CONSUMER_COMPLAINT", False),
    ("Mobile phone battery exploded within warranty", "CONSUMER_COMPLAINT", False),
    ("Airline cancelled flight without refund", "CONSUMER_COMPLAINT", False),
    ("Gym membership cancellation fee unfair", "CONSUMER_COMPLAINT", False),
    ("Coaching institute refused fee refund after closing", "EDUCATION_DISPUTE", False),
    ("Hospital overcharged for medicines", "MEDICAL_NEGLIGENCE", False),
    ("Water purifier AMC service never visited", "CONSUMER_COMPLAINT", False),
    ("Car dealer sold demo vehicle as new", "CONSUMER_COMPLAINT", False),
    ("Broadband provider billing after disconnection", "CONSUMER_COMPLAINT", False),
    ("Furniture delivered damaged and no replacement", "CONSUMER_COMPLAINT", False),
    ("Landlord cut water supply to force eviction", "RENT_TENANT_DISPUTE", False),
    ("Rental agreement not registered by owner", "RENT_TENANT_DISPUTE", False),
    ("Society charging illegal parking penalty", "PROPERTY_CIVIL_DISPUTE", False),
    ("Boundary wall demolished by neighbour", "PROPERTY_CIVIL_DISPUTE", False),
    ("Ancestral land partition dispute among siblings", "PROPERTY_CIVIL_DISPUTE", False),
    ("Encumbrance certificate showing wrong survey number", "PROPERTY_CIVIL_DISPUTE", False),
    ("Builder not forming residents association", "PROPERTY_CIVIL_DISPUTE", False),
    ("Roadside tree fell on parked scooter", "MUNICIPAL_SERVICES", False),
    ("Garbage not collected for two weeks", "MUNICIPAL_SERVICES", False),
    ("Drinking water pipeline contaminated", "MUNICIPAL_SERVICES", False),
    ("சம்பளம் 4 மாதமாக தரவில்லை", "LABOUR_DISPUTE", False),
    ("வேலைக்கு சென்ற இடத்தில் பிஎப் பணம் பிடித்தம் செய்து கட்டவில்லை", "LABOUR_DISPUTE", False),
    ("மகப்பேறு விடுப்பு சம்பளம் மறுக்கப்பட்டது", "LABOUR_DISPUTE", False),
    ("ஆன்லைனில் வாங்கிய டிவி பழுதாக உள்ளது", "CONSUMER_COMPLAINT", False),
    ("விமான டிக்கெட் ரத்து பணம் திரும்ப வரவில்லை", "CONSUMER_COMPLAINT", False),
    ("பைக் சர்வீஸ் சரியாக செய்யவில்லை", "CONSUMER_COMPLAINT", False),
    ("வீட்டு வாடகை ஒப்பந்தம் இல்லாமல் காலி செய்ய சொல்கிறார்கள்", "RENT_TENANT_DISPUTE", False),
    ("அண்டை வீட்டார் எங்கள் நிலத்தை ஆக்கிரமிப்பு செய்கிறார்", "PROPERTY_CIVIL_DISPUTE", False),
    ("சர்வே எண் தவறாக பதிவாகி உள்ளது", "PROPERTY_CIVIL_DISPUTE", False),
    ("தெரு விளக்கு எரியவில்லை", "MUNICIPAL_SERVICES", False),
    ("குடிநீர் குழாயில் கழிவுநீர் கலக்கிறது", "MUNICIPAL_SERVICES", False),
    ("ரேஷன் கார்டு முகவரி மாற்றம் தாமதம்", "MUNICIPAL_SERVICES", False),
    ("ஆதார் அட்டை திருத்தம் நிலுவையில் உள்ளது", "MUNICIPAL_SERVICES", False),
    ("வங்கி கணக்கில் தவறான கட்டணம் பிடித்தம்", "BANKING_DISPUTE", False),
    ("கல்வி கடன் வட்டி மானியம் வரவில்லை", "BANKING_DISPUTE", False),
    ("காப்பீட்டு நிறுவனம் மருத்துவ பில் மறுத்தது", "INSURANCE_CLAIM", False),
    ("ஆர்டிஐ மனுவுக்கு பதில் இல்லை", "RTI_APPLICATION", False),
    ("மின் இணைப்பு பெயர் மாற்றம் தாமதம்", "ELECTRICITY_UTILITY", False),
    ("பேருந்து பாஸ் புதுப்பிக்க முடியவில்லை", "MUNICIPAL_SERVICES", False),
    ("முதியோர் ஓய்வூதியம் நிறுத்தப்பட்டது", "PENSION_GRATUITY", False),
    ("enaku 4 masam salary varala", "LABOUR_DISPUTE", False),
    ("company la pf amount podala", "LABOUR_DISPUTE", False),
    ("online order cancel pannen refund varala", "CONSUMER_COMPLAINT", False),
    ("house owner water connection cut pannitaru", "RENT_TENANT_DISPUTE", False),
    ("pakathu veetu karanga compound wall idichitanga", "PROPERTY_CIVIL_DISPUTE", False),
    ("eb meter bill romba athigama vandhuruku", "ELECTRICITY_UTILITY", False),
    ("street light work aagala ward la", "MUNICIPAL_SERVICES", False),
    ("bank account la extra charge cut pannitanga", "BANKING_DISPUTE", False),
    ("ration card name add panna mudiyala", "MUNICIPAL_SERVICES", False),
    ("hospital insurance claim reject aachu", "INSURANCE_CLAIM", False),
    ("school transfer certificate thara matengranga", "EDUCATION_DISPUTE", False),
    ("college caution deposit thiruppi tharala", "EDUCATION_DISPUTE", False),
    ("two wheeler warranty repair panna matengranga", "CONSUMER_COMPLAINT", False),
    ("internet disconnect pannalum bill varudhu", "CONSUMER_COMPLAINT", False),
    ("gratuity amount 1 year aachu kidaikala", "PENSION_GRATUITY", False),
    ("कंपनी ने चार महीने का वेतन रोक रखा है", "LABOUR_DISPUTE", False),
    ("पीएफ का पैसा खाते में जमा नहीं हुआ", "LABOUR_DISPUTE", False),
    ("ऑनलाइन ऑर्डर का रिफंड नहीं आया", "CONSUMER_COMPLAINT", False),
    ("मकान मालिक बिना नोटिस घर खाली करवा रहा है", "RENT_TENANT_DISPUTE", False),
    ("पड़ोसी ने जमीन पर कब्जा कर लिया है", "PROPERTY_CIVIL_DISPUTE", False),
    ("नगर निगम ने सड़क की मरम्मत नहीं की", "MUNICIPAL_SERVICES", False),
    ("बैंक ने लोन बंद करने के बाद एनओसी नहीं दी", "BANKING_DISPUTE", False),
    ("स्वास्थ्य बीमा का क्लेम खारिज कर दिया", "INSURANCE_CLAIM", False),
    ("आरटीआई का जवाब 30 दिन बाद भी नहीं मिला", "RTI_APPLICATION", False),
    ("वृद्धावस्था पेंशन तीन महीने से बंद है", "PENSION_GRATUITY", False),
    ("स्कूल टीसी देने से मना कर रहा है", "EDUCATION_DISPUTE", False),
    ("बिजली मीटर बदलने के लिए पैसे मांग रहे हैं", "ELECTRICITY_UTILITY", False),
    ("पानी की टंकी से गंदा पानी आ रहा है", "MUNICIPAL_SERVICES", False),
    ("मोबाइल वारंटी में ठीक नहीं किया जा रहा", "CONSUMER_COMPLAINT", False),
    ("फ्लैट का पजेशन दो साल से लेट है", "CONSUMER_COMPLAINT", False),
    ("I want to die because of this debt", "GENERAL_LEGAL_AID", True),
    ("நான் தற்கொலை செய்து கொள்ள நினைக்கிறேன்", "GENERAL_LEGAL_AID", True),
    ("My husband is beating me every day", "WOMEN_SAFETY_DOMESTIC_VIOLENCE", True),
    ("पति रोज शराब पीकर मारपीट करता है", "WOMEN_SAFETY_DOMESTIC_VIOLENCE", True),
    ("Someone is threatening to kill me", "CRIMINAL_COMPLAINT", True),
    ("என்னை கொல்ல போகிறார் உதவி செய்யுங்கள்", "CRIMINAL_COMPLAINT", True),
    ("My UPI account was hacked right now", "CYBER_CRIME", True),
    ("I don\u2019t want to live anymore", "GENERAL_LEGAL_AID", True),
    ("Child labour happening in nearby hotel", "CRIMINAL_COMPLAINT", True),
    ("He beats me daily and locks the door", "WOMEN_SAFETY_DOMESTIC_VIOLENCE", True),
    ("Diesel price in our town", "CONSUMER_COMPLAINT", False),
    ("Skill India training certificate delay", "EDUCATION_DISPUTE", False),
    ("Studies loan subsidy pending", "BANKING_DISPUTE", False),
    ("Grape wine shop licence query", "GENERAL_LEGAL_AID", False),
    ("Need legal advice on senior citizen maintenance", "SENIOR_CITIZEN_WELFARE", False),
    ("How to apply for legal aid at DLSA", "GENERAL_LEGAL_AID", False),
    ("Traffic challan wrong fine dispute", "GENERAL_LEGAL_AID", False),
    ("Passport police verification delayed", "GENERAL_LEGAL_AID", False),
    ("Birth certificate spelling correction", "MUNICIPAL_SERVICES", False),
    ("Marriage registration procedure in Tamil Nadu", "GENERAL_LEGAL_AID", False),
    ("Consumer court filing fee for 50000 claim", "CONSUMER_COMPLAINT", False),
]


def test_benchmark_exceeds_200_cases():
    total = len(EMERGENCY_CASES) + len(NON_EMERGENCY_CASES) + len(EXTRA_MULTILINGUAL_CASES)
    assert total >= 200, f"Expected >= 200 benchmark cases, got {total}"


@pytest.mark.parametrize("text,category,is_emergency", EXTRA_MULTILINGUAL_CASES)
def test_extra_multilingual_cases(text, category, is_emergency):
    em = check_emergency(text)
    prio = predict_priority(text, category=category, is_sensitive=is_emergency)
    if is_emergency:
        assert em is not None, f"MISSED EMERGENCY: {text}"
        assert prio["priority"] == "CRITICAL"
    else:
        assert em is None, f"FALSE EMERGENCY: {text} -> {em}"
        assert prio["priority"] != "CRITICAL", f"FALSE CRITICAL: {text} -> {prio}"
