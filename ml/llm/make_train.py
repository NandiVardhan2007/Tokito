"""Writes train.jsonl for the extractor: messages put together from phrases, in five language styles, plus real everyday messages
that hold no task. "what" stays in the language of the message; "when" is always English, because the app's date reader is.
Anything close to a test message is thrown away."""
import json, random, re, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent.parent))
import eval_real
from eval_set import ROWS
from real_messages import load

R = random.Random(7)
LANGS = ("en", "hinglish", "hi", "tenglish", "te")
W, P, A = "Work", "Personal", "Academic"

# en: do, done | hinglish and hi: to do, please do, done | tenglish and te: must do, do, doing, done
VERBS = {
    "pay": (("pay", "paid"), ("bharna", "bhar dena", "bhar diya"), ("भरना", "भर देना", "भर दिया"), ("kattali", "kattandi", "kattadam", "kattesanu"), ("కట్టాలి", "కట్టండి", "కట్టడం", "కట్టేశాను")),
    "send": (("send", "sent"), ("bhejna", "bhej dena", "bhej diya"), ("भेजना", "भेज देना", "भेज दिया"), ("pampali", "pampinchu", "pampadam", "pampesanu"), ("పంపాలి", "పంపించండి", "పంపడం", "పంపేశాను")),
    "submit": (("submit", "submitted"), ("jama karna", "submit kar dena", "submit kar diya"), ("जमा करना", "जमा कर देना", "जमा कर दिया"), ("submit cheyyali", "submit cheyyandi", "submit cheyyadam", "submit chesanu"), ("సమర్పించాలి", "సమర్పించండి", "సమర్పించడం", "సమర్పించాను")),
    "bring": (("bring", "brought"), ("lana", "le aana", "le aaya"), ("लाना", "ले आना", "ले आया"), ("tevali", "teesukura", "tevadam", "techanu"), ("తేవాలి", "తీసుకురండి", "తేవడం", "తెచ్చాను")),
    "buy": (("buy", "bought"), ("kharidna", "kharid lena", "kharid liya"), ("खरीदना", "खरीद लेना", "खरीद लिया"), ("konali", "konandi", "konadam", "konesanu"), ("కొనాలి", "కొనండి", "కొనడం", "కొనేశాను")),
    "book": (("book", "booked"), ("book karna", "book kar dena", "book kar diya"), ("बुक करना", "बुक कर देना", "बुक कर दिया"), ("book cheyyali", "book chey", "book cheyyadam", "book chesanu"), ("బుక్ చేయాలి", "బుక్ చేయండి", "బుక్ చేయడం", "బుక్ చేశాను")),
    "collect": (("collect", "collected"), ("lena", "le lena", "le liya"), ("लेना", "ले लेना", "ले लिया"), ("teesukovali", "teesuko", "teesukovadam", "teesukunnanu"), ("తీసుకోవాలి", "తీసుకోండి", "తీసుకోవడం", "తీసుకున్నాను")),
    "finish": (("finish", "finished"), ("khatam karna", "khatam kar lena", "khatam kar diya"), ("पूरा करना", "पूरा कर लेना", "पूरा कर दिया"), ("finish cheyyali", "finish chey", "finish cheyyadam", "finish chesanu"), ("పూర్తి చేయాలి", "పూర్తి చేయండి", "పూర్తి చేయడం", "పూర్తి చేశాను")),
    "renew": (("renew", "renewed"), ("renew karna", "renew kara lena", "renew kara liya"), ("रिन्यू कराना", "रिन्यू करा लेना", "रिन्यू करा लिया"), ("renew cheyyali", "renew cheyinchu", "renew cheyyadam", "renew chesanu"), ("రెన్యూ చేయాలి", "రెన్యూ చేయించండి", "రెన్యూ చేయడం", "రెన్యూ చేశాను")),
    "call": (("call", "called"), ("phone karna", "phone kar lena", "phone kar liya"), ("फोन करना", "फोन कर लेना", "फोन कर लिया"), ("phone cheyyali", "phone chey", "phone cheyyadam", "phone chesanu"), ("ఫోన్ చేయాలి", "ఫోన్ చెయ్యి", "ఫోన్ చేయడం", "ఫోన్ చేశాను")),
    "check": (("check", "checked"), ("check karna", "check kar lena", "check kar liya"), ("चेक करना", "चेक कर लेना", "चेक कर लिया"), ("check cheyyali", "check chey", "check cheyyadam", "check chesanu"), ("చెక్ చేయాలి", "చెక్ చేయండి", "చెక్ చేయడం", "చెక్ చేశాను")),
}
# verb, category, feminine in Hindi, then the thing in each language
THINGS = [r.split("|") for r in """pay|P|0|the electricity bill|bijli ka bill|बिजली का बिल|current bill|కరెంటు బిల్లు
pay|P|0|the water bill|pani ka bill|पानी का बिल|water bill|నీటి బిల్లు
pay|P|0|the house rent|ghar ka kiraya|घर का किराया|inti adde|ఇంటి అద్దె
pay|P|0|the rent|rent|किराया|rent|అద్దె
pay|A|1|the college fee|college ki fees|कॉलेज की फीस|college fee|కాలేజీ ఫీజు
pay|P|1|the school fees|bachon ki school fees|स्कूल की फीस|pillala school fees|పిల్లల స్కూల్ ఫీజు
pay|A|1|the exam fee|exam fees|परीक्षा की फीस|exam fee|పరీక్ష ఫీజు
pay|P|1|the loan EMI|loan ki EMI|लोन की ईएमआई|loan EMI|లోన్ ఈఎంఐ
pay|P|0|the credit card bill|credit card ka bill|क्रेडिट कार्ड का बिल|credit card bill|క్రెడిట్ కార్డ్ బిల్లు
pay|P|0|the property tax|property tax|प्रॉपर्टी टैक्स|inti pannu|ఇంటి పన్ను
pay|P|0|the insurance premium|insurance ka premium|बीमा का प्रीमियम|insurance premium|ఇన్సూరెన్స్ ప్రీమియం
pay|A|1|the hostel fee|hostel fees|हॉस्टल की फीस|hostel fee|హాస్టల్ ఫీజు
send|W|1|the report|report|रिपोर्ट|report|రిపోర్ట్
send|W|0|the invoice|invoice|इनवॉइस|invoice|ఇన్‌వాయిస్
send|W|1|the sales figures|sales ki sheet|सेल्स की शीट|sales sheet|సేల్స్ షీట్
send|W|1|your timesheet|apni timesheet|अपनी टाइमशीट|nee timesheet|మీ టైమ్‌షీట్
send|W|0|the quotation to the client|client ko quotation|क्लाइंट को कोटेशन|client ki quotation|క్లయింట్‌కి కొటేషన్
send|W|0|your resume|apna resume|अपना रिज्यूमे|nee resume|మీ రెజ్యూమే
send|A|0|the class notes|class ke notes|क्लास के नोट्स|class notes|క్లాస్ నోట్స్
send|P|0|money home|ghar paise|घर पैसे|intiki dabbulu|ఇంటికి డబ్బులు
send|P|1|the wedding photos|shaadi ki photo|शादी की फोटो|pelli photos|పెళ్లి ఫోటోలు
send|W|1|the slides|slides|स्लाइड्स|slides|స్లైడ్స్
submit|A|0|the assignment|assignment|असाइनमेंट|assignment|అసైన్‌మెంట్
submit|A|0|the homework|homework|होमवर्क|homework|హోంవర్క్
submit|A|1|the lab record|lab record|लैब रिकॉर्ड|lab record|ల్యాబ్ రికార్డు
submit|A|1|the project report|project report|प्रोजेक्ट रिपोर्ट|project report|ప్రాజెక్ట్ రిపోర్ట్
submit|A|0|the exam form|exam ka form|परीक्षा का फॉर्म|exam form|పరీక్ష ఫారం
submit|A|0|the scholarship form|scholarship ka form|छात्रवृत्ति का फॉर्म|scholarship form|స్కాలర్‌షిప్ ఫారం
submit|W|0|the expense claim|expense claim|खर्च का बिल|expense claim|ఖర్చుల బిల్లు
submit|P|0|the KYC documents|KYC ke kagaz|केवाईसी के कागज|KYC papers|కేవైసీ పత్రాలు
submit|W|0|the leave form|chutti ka form|छुट्टी का फॉर्म|leave form|సెలవు ఫారం
submit|W|0|the tender papers|tender ke papers|टेंडर के कागज|tender papers|టెండర్ పత్రాలు
bring|P|0|milk|doodh|दूध|palu|పాలు
bring|P|1|vegetables|sabzi|सब्जी|kuragayalu|కూరగాయలు
bring|P|1|the medicines|dawai|दवाई|mandulu|మందులు
bring|P|0|the groceries|ghar ka saman|घर का सामान|sarukulu|సరుకులు
bring|P|0|a cake|cake|केक|cake|కేక్
bring|A|0|your ID card|apna ID card|अपना आईडी कार्ड|nee ID card|మీ ఐడీ కార్డు
bring|A|1|the record book|record book|रिकॉर्ड बुक|record book|రికార్డ్ బుక్
bring|W|0|the signed papers|sign kiye hue papers|साइन किए हुए कागज|sign chesina papers|సంతకం చేసిన పత్రాలు
buy|P|0|a birthday gift|birthday gift|जन्मदिन का तोहफा|birthday gift|పుట్టినరోజు బహుమతి
buy|P|0|rice and dal|chawal aur dal|चावल और दाल|biyyam pappu|బియ్యం, పప్పు
buy|P|0|school shoes|school ke joote|स्कूल के जूते|school shoes|స్కూల్ బూట్లు
buy|A|1|the textbook|textbook|किताब|textbook|పాఠ్యపుస్తకం
buy|P|0|fruits|phal|फल|pandlu|పండ్లు
book|P|1|the train tickets|train ki ticket|ट्रेन की टिकट|train tickets|రైలు టికెట్లు
book|P|0|the gas cylinder|gas cylinder|गैस सिलेंडर|gas cylinder|గ్యాస్ సిలిండర్
book|P|1|a cab|cab|कैब|cab|క్యాబ్
book|P|0|a hotel room|hotel ka kamra|होटल का कमरा|hotel room|హోటల్ గది
book|W|0|the meeting room|meeting room|मीटिंग रूम|meeting room|మీటింగ్ రూమ్
book|P|1|the bus seats|bus ki seat|बस की सीट|bus seats|బస్ సీట్లు
collect|P|0|the parcel|parcel|पार्सल|parcel|పార్సిల్
collect|A|0|the hall ticket|hall ticket|हॉल टिकट|hall ticket|హాల్ టికెట్
collect|P|1|the blood test report|blood test ki report|खून की जांच की रिपोर्ट|blood test report|రక్త పరీక్ష రిపోర్ట్
collect|P|0|clothes from the tailor|darzi se kapde|दर्जी से कपड़े|tailor daggara battalu|టైలర్ దగ్గర బట్టలు
collect|A|0|the degree certificate|degree certificate|डिग्री सर्टिफिकेट|degree certificate|డిగ్రీ సర్టిఫికెట్
finish|W|0|the design|design|डिज़ाइन|design|డిజైన్
finish|A|0|chapter 4|chapter 4|चौथा अध्याय|chapter 4|నాలుగో పాఠం
finish|W|0|the budget sheet|budget ka kaam|बजट का काम|budget pani|బడ్జెట్ పని
finish|W|1|the presentation|presentation|प्रेजेंटेशन|presentation|ప్రెజెంటేషన్
renew|P|0|the bike insurance|bike ka insurance|बाइक का बीमा|bike insurance|బైక్ ఇన్సూరెన్స్
renew|P|0|the driving licence|driving licence|ड्राइविंग लाइसेंस|driving licence|డ్రైవింగ్ లైసెన్స్
renew|P|0|the mobile recharge|mobile recharge|मोबाइल रिचार्ज|mobile recharge|మొబైల్ రీఛార్జ్
renew|P|0|the passport|passport|पासपोर्ट|passport|పాస్‌పోర్ట్
call|P|0|dad|papa ko|पापा को|nanna ki|నాన్నకి
call|P|0|mom|maa ko|माँ को|amma ki|అమ్మకి
call|P|0|uncle|chacha ko|चाचा को|babai ki|బాబాయికి
call|P|0|the plumber|plumber ko|प्लंबर को|plumber ki|ప్లంబర్‌కి
call|P|0|the landlord|makaan malik ko|मकान मालिक को|owner ki|ఇంటి యజమానికి
call|W|0|the client|client ko|क्लाइंट को|client ki|క్లయింట్‌కి
call|W|0|HR|HR ko|एचआर को|HR ki|హెచ్‌ఆర్‌కి
call|A|0|the class teacher|class teacher ko|क्लास टीचर को|class teacher ki|క్లాస్ టీచర్‌కి
call|P|0|the bank|bank ko|बैंक को|bank ki|బ్యాంకుకి
check|W|1|the server logs|server logs|सर्वर लॉग|server logs|సర్వర్ లాగ్స్
check|W|0|the contract|contract|कॉन्ट्रैक्ट|contract|కాంట్రాక్ట్
check|A|1|the exam timetable|exam ki date sheet|परीक्षा की समय सारणी|exam timetable|పరీక్ష టైమ్‌టేబుల్
check|W|0|the code changes|code|कोड|code|కోడ్""".splitlines()]
EVENTS = [r.split("|") for r in """W|1|team meeting|team meeting|टीम मीटिंग|team meeting|టీమ్ మీటింగ్
W|1|meeting with the client|client ke saath meeting|क्लाइंट के साथ मीटिंग|client tho meeting|క్లయింట్‌తో మీటింగ్
W|0|job interview|job interview|नौकरी का इंटरव्यू|job interview|ఉద్యోగ ఇంటర్వ్యూ
W|1|call with the vendor|vendor ke saath call|वेंडर के साथ कॉल|vendor tho call|వెండర్‌తో కాల్
W|1|safety training|safety training|सेफ्टी ट्रेनिंग|safety training|సేఫ్టీ ట్రైనింగ్
W|1|project demo|project ki demo|प्रोजेक्ट की डेमो|project demo|ప్రాజెక్ట్ డెమో
A|1|maths class|maths ki class|गणित की क्लास|maths class|లెక్కల క్లాస్
A|1|extra class|extra class|एक्स्ट्रा क्लास|extra class|ఎక్స్‌ట్రా క్లాస్
A|0|physics exam|physics ka exam|भौतिकी का पेपर|physics exam|ఫిజిక్స్ పరీక్ష
A|0|viva|viva|वाइवा|viva|వైవా
A|0|unit test|unit test|यूनिट टेस्ट|unit test|యూనిట్ టెస్ట్
A|0|seminar|seminar|सेमिनार|seminar|సెమినార్
A|0|lab exam|lab exam|प्रैक्टिकल परीक्षा|lab exam|ల్యాబ్ పరీక్ష
P|0|doctor appointment|doctor ka appointment|डॉक्टर का अपॉइंटमेंट|doctor appointment|డాక్టర్ అపాయింట్‌మెంట్
P|0|eye check-up|aankhon ka checkup|आँखों की जांच|kalla checkup|కళ్ళ పరీక్ష
P|1|flight to Mumbai|Mumbai ki flight|मुंबई की फ्लाइट|Mumbai flight|ముంబై ఫ్లైట్
P|1|train to Vizag|Vizag ki train|विजाग की ट्रेन|Vizag train|వైజాగ్ రైలు
P|1|cousin's wedding|cousin ki shaadi|भाई की शादी|akka pelli|అక్క పెళ్లి
P|1|birthday party|birthday party|जन्मदिन की पार्टी|birthday party|పుట్టినరోజు పార్టీ
P|1|puja at home|ghar par puja|घर पर पूजा|intlo puja|ఇంట్లో పూజ
P|1|parent teacher meeting|parent teacher meeting|पेरेंट टीचर मीटिंग|parent teacher meeting|పేరెంట్ టీచర్ మీటింగ్
P|1|society meeting|society ki meeting|सोसाइटी की बैठक|apartment meeting|అపార్ట్‌మెంట్ మీటింగ్
P|1|vaccination|vaccination|टीकाकरण|vaccination|టీకా""".splitlines()]
NAMES = {"en": "Ravi Priya Suresh Anjali Kiran Meena Arjun Sir Mom Dad HR Lakshmi Vikram Neha Boss".split(), "hi": "रवि प्रिया सुरेश अंजलि किरण मीना पापा मम्मी".split(), "te": "రవి ప్రియ సురేష్ అంజలి కిరణ్ లక్ష్మి అమ్మ నాన్న".split()}
DAYS = list(zip("Monday Tuesday Wednesday Thursday Friday Saturday Sunday".split(), "somvar mangalvar budhvar guruvar shukravar shanivar ravivar".split(), "सोमवार मंगलवार बुधवार गुरुवार शुक्रवार शनिवार रविवार".split(), "somavaram mangalavaram budhavaram guruvaram sukravaram sanivaram adivaram".split(), "సోమవారం మంగళవారం బుధవారం గురువారం శుక్రవారం శనివారం ఆదివారం".split()))
MONTHS = list(zip("January February March April May June July August September October November December".split(), "जनवरी फरवरी मार्च अप्रैल मई जून जुलाई अगस्त सितंबर अक्टूबर नवंबर दिसंबर".split(), "జనవరి ఫిబ్రవరి మార్చి ఏప్రిల్ మే జూన్ జూలై ఆగస్టు సెప్టెంబర్ అక్టోబర్ నవంబర్ డిసెంబర్".split()))

def day(lang):
    """(as written, in English). A weekday, a day word or a date."""
    i = LANGS.index(lang); k = R.random()
    if k < .3: return ({"en": "tomorrow", "hinglish": "kal", "hi": "कल", "tenglish": "repu", "te": "రేపు"}[lang], "tomorrow")
    if k < .5: return ({"en": "today", "hinglish": "aaj", "hi": "आज", "tenglish": R.choice(["ivala", "ee roju", "eeroju"]), "te": R.choice(["ఈ రోజు", "ఇవాళ", "ఈరోజు"])}[lang], "today")
    if k < .8:
        d = R.choice(DAYS); w = d[i]
        if lang in ("hinglish", "tenglish") and R.random() < .6: w = d[0].lower()
        return (w, d[0])
    n, m = R.randint(1, 28), R.choice(MONTHS); short = m[0][:3]
    w = {"en": R.choice([f"{n} {short}", f"{m[0]} {n}", f"{n} {m[0]}"]), "hinglish": f"{n} {m[0]}", "hi": f"{n} {m[1]}", "tenglish": f"{m[0]} {n}", "te": R.choice([f"{m[2]} {n}", f"{n} {m[2]}"])}[lang]
    return (w, f"{n} {m[0]}")

def clock(lang):
    """(as written, in English); the part of the day decides AM or PM, and without one the waking hour does."""
    h = R.randint(1, 12); half = R.random() < .2; part = R.choice(["m", "a", "e", "n", ""])
    h = {"m": R.randint(6, 11), "a": R.choice([12, 1, 2, 3, 4]), "e": R.randint(4, 7), "n": R.randint(8, 11), "": h}[part]
    pm = {"m": False, "a": True, "e": True, "n": True, "": h < 7 or h == 12}[part]
    english = f"{h}{':30' if half else ''} {'PM' if pm else 'AM'}"
    if lang == "en": return (R.choice([english, english.lower(), english.lower().replace(" ", ""), english.replace(" ", "")]), english)
    words = {"hinglish": dict(m="subah ", a="dopahar ", e="shaam ", n="raat "), "hi": dict(m="सुबह ", a="दोपहर ", e="शाम ", n="रात "), "tenglish": dict(m="udayam ", a="madhyahnam ", e="sayantram ", n="ratri "), "te": dict(m="ఉదయం ", a="మధ్యాహ్నం ", e="సాయంత్రం ", n="రాత్రి ")}[lang]
    w = words.get(part, "")
    if lang == "hinglish": return ((w + (f"saadhe {h} baje" if half else f"{h} baje")), english)
    if lang == "hi": return ((w + (f"साढ़े {h} बजे" if half else f"{h} बजे")), english)
    if lang == "tenglish": return ((w + (f"{h}:30" if half else str(h))), english)
    return ((w + (f"{h}:30" if half else str(h))), english)

def when(lang, deadline):
    """(before the action, in English). A deadline says "by", an event says "at"."""
    k = R.random(); d, de = day(lang); c, ce = clock(lang)
    if k < .08 and deadline: return ("", "")
    if k < .2:
        part = {"en": ("tonight", "this evening"), "hinglish": ("aaj raat", "aaj shaam"), "hi": ("आज रात", "आज शाम"), "tenglish": ("ee roju ratri", "ee roju sayantram"), "te": ("ఈ రోజు రాత్రి", "ఈ రోజు సాయంత్రం")}[lang]
        i = R.randint(0, 1); w, e = part[i], ("tonight", "today evening")[i]
        return (w + ({"en": "", "hinglish": " tak", "hi": " तक", "tenglish": " lopu", "te": " లోపు"}[lang] if deadline and lang != "en" and R.random() < .6 else ""), e)
    if k < .55:  # day only
        if lang == "en": return ((R.choice(["by ", "before ", "on or before "]) if deadline else "on " if de not in ("today", "tomorrow") else "") + d, de)
        if deadline: return (d + {"hinglish": " tak", "hi": " तक", "tenglish": " lopu", "te": " లోపు"}[lang], de)
        return (d + ("" if de in ("today", "tomorrow") or lang in ("tenglish", "te") else {"hinglish": " ko", "hi": " को"}[lang]), de)
    if k < .68:  # clock only
        if lang == "en": return (("by " if deadline else "at ") + c, ce)
        return (c + {"hinglish": " tak" if deadline else "", "hi": " तक" if deadline else "", "tenglish": " lopu" if deadline else R.choice([" ki", " gantalaki"]), "te": " గంటల లోపు" if deadline else " గంటలకు"}[lang], ce)
    if k < .74:
        n = R.randint(2, 9)
        return ({"en": f"in {n} days", "hinglish": f"{n} din mein", "hi": f"{n} दिन में", "tenglish": f"{n} rojullo", "te": f"{n} రోజుల్లో"}[lang], f"in {n} days")
    e = f"{de} {ce}"
    if lang == "en": return (R.choice([f"{'by' if deadline else 'at'} {c} {d if de in ('today', 'tomorrow') else 'on ' + d}", f"{'by ' if deadline else ''}{d} {c}", f"{d} {'by' if deadline else 'at'} {c}"]), e)
    return (f"{d} {c}" + {"hinglish": " tak" if deadline else "", "hi": " तक" if deadline else "", "tenglish": " lopu" if deadline else R.choice([" ki", " gantalaki"]), "te": " గంటల లోపు" if deadline else " గంటలకు"}[lang], e)

def feminine(s, f):
    if not int(f): return s
    for a, b in ((r"na$", "ni"), (r"ना$", "नी"), (r"diya$", "di"), (r"दिया$", "दी"), (r"liya$", "li"), (r"लिया$", "ली"), (r"aaya$", "aayi"), (r"आया$", "आई")):
        s = re.sub(a, b, s)
    return s

OPEN = {"en": ["", "", "", "Hey, ", "Please ", "Reminder: ", "Hi team, ", "Guys, ", "Pls ", "Just a reminder, "], "hinglish": ["", "", "", "bhai ", "yaar ", "suno, ", "please ", "beta "], "hi": ["", "", "", "कृपया ", "सुनो, ", "याद रहे, ", "भाई, ", "बेटा, "], "tenglish": ["", "", "", "mama ", "ra ", "anna ", "please ", "vinu, "], "te": ["", "", "", "దయచేసి ", "గుర్తుంచుకో, ", "అన్నా, ", "విను, "]}
SHUT = {"en": ["", "", "", ". Thanks", ", it's important", ". Don't be late", ", ok?", "!!", ". Let me know once done"], "hinglish": ["", "", "", ", bhoolna mat", " zaroor", " yaar", ", theek hai?", ", warna problem ho jayegi"], "hi": ["", "", "", ", भूलना मत", "।", ", जरूरी है", ", ठीक है?"], "tenglish": ["", "", "", ", marchipovaddu", " ra", " please", ", sare na?", ", chala important"], "te": ["", "", "", ", మర్చిపోవద్దు", ".", ", చాలా ముఖ్యం", ", సరేనా?"]}
URGENT = {"en": [" URGENT", ", urgent", " asap"], "hinglish": [" jaldi", ", urgent hai"], "hi": [", बहुत जरूरी है", " जल्दी"], "tenglish": [" tondaraga", ", urgent"], "te": [" త్వరగా", ", అత్యవసరం"]}

def cat(c): return {"W": W, "P": P, "A": A}[c]
def plain(s): return re.sub(r"^(the|a|your) ", "", s)
def title(s): return s[:1].upper() + s[1:]

def task(lang):
    i = LANGS.index(lang); who = "me"
    if R.random() < .33:  # something happening at a time
        row = R.choice(EVENTS); category, name = cat(row[0]), row[2 + i]; t, e = when(lang, False)
        f = {"en": [f"{name} {t}", f"we have {name} {t}", f"{name} is scheduled {t}", f"{name} {t}, please be on time", f"your {name} is confirmed for {re.sub('^(on|at) ', '', t)}", f"{name} moved to {re.sub('^(on|at) ', '', t)}"],
             "hinglish": [f"{t} {name} hai", f"{t} {name} hai, time pe aana", f"{name} {t} hai"], "hi": [f"{t} {name} है", f"{t} {name} है, समय पर पहुँचना", f"{name} {t} है"],
             "tenglish": [f"{t} {name} undi", f"{t} {name} undi, time ki ra", f"{name} {t} undi"], "te": [f"{t} {name} ఉంది", f"{t} {name} ఉంది, టైమ్‌కి రండి", f"{name} {t} ఉంది"]}[lang]
        s, what = R.choice(f), title(name)
    elif R.random() < .15:  # the notice a company sends
        row = R.choice([r for r in THINGS if r[0] in ("pay", "renew")]); name = row[3 + i]; category = cat(row[1]); d, e = day(lang); amt = R.randint(150, 30000)
        thing = plain(name); pay = R.choice(["Pay now", "Please pay on time", "Ignore if already paid", "Pay at the office"])
        s = {"en": R.choice([f"Your {thing} of Rs {amt} is due {'' if e in ('today', 'tomorrow') else 'on '}{d}. {pay}.", f"Dear customer, last date for {thing} is {d}. Amount: Rs.{amt}", f"{title(thing)}: Rs {amt} pending, due date {d}"]),
             "hinglish": R.choice([f"aapka {thing} Rs {amt} ka hai, last date {d}", f"{thing} ki last date {d} hai, Rs {amt}"]), "hi": R.choice([f"{thing} ₹{amt} बाकी है, आखिरी तारीख {d}", f"{thing} की अंतिम तिथि {d} है"]),
             "tenglish": R.choice([f"mee {thing} Rs {amt} undi, last date {d}", f"{thing} ki last date {d}"]), "te": R.choice([f"మీ {thing} ₹{amt} బాకీ ఉంది, చివరి తేదీ {d}", f"{thing} చివరి తేదీ {d}"])}[lang]
        v = VERBS[row[0]][i]; what = {"en": title(f"{v[0]} {thing}")}.get(lang, title(f"{name} {v[0]}"))
        if R.random() < .15: who = ""
    else:
        row = R.choice(THINGS); v = VERBS[row[0]][i]; name = row[3 + i]; category = cat(row[1]); t, e = when(lang, True if R.random() < .7 else False)
        if lang == "en":
            act = f"{v[0]} {name}"; what = title(f"{v[0]} {plain(name)}")
            s = R.choice([f"{act} {t}", f"{act} {t}", f"don't forget to {act} {t}", f"you need to {act} {t}", f"can you {act} {t}?", f"remember to {act} {t}", f"{t + ', ' if t else ''}{act}", f"{plain(name)} has to be {v[1]} {t}", f"make sure you {act} {t}"])
        elif lang in ("hinglish", "hi"):
            hai, bhool, hoga, kya = ("hai", "karna mat bhoolna", "padega", "kya tum") if lang == "hinglish" else ("है", "मत भूलना", "पड़ेगा", "क्या तुम")
            inf = feminine(v[0], row[2]); what = title(f"{name} {v[0]}")
            s = R.choice([f"{t} {name} {inf} {hai}", f"{t} {name} {v[1]}", f"{t} {name} {v[1]}", f"{name} {t} {v[1]}", f"{t} {name} {v[0]} " + ("mat bhoolna" if lang == "hinglish" else "मत भूलना"), f"{name} {v[1]} {t}"])
        else:
            what = title(f"{name} {v[0]}"); forget = "marchipoku" if lang == "tenglish" else "మర్చిపోకు"
            s = R.choice([f"{t} {name} {v[0]}", f"{t} {name} {v[1]}", f"{t} {name} {v[1]}", f"{name} {t} {v[1]}", f"{t} {name} {v[2]} {forget}", f"{name} {v[1]} {t}"])
        if row[0] == "call": who = plain(name) if lang == "en" else re.sub(r"( ko| को| ki|కి)$", "", name).strip("\u200c")
    urgent = R.random() < .15
    s = R.choice(OPEN[lang]) + s.strip() + (R.choice(URGENT[lang]) if urgent else R.choice(SHUT[lang]))
    urgency = "High" if urgent or e.startswith(("today", "tonight")) or re.fullmatch(r"[\d: ]+[AP]M", e) else "Medium" if e else "Low"
    return s, dict(what=what, when=e, who=who, category=category, urgency=urgency, confidence=.95 if e else .85)

# Everyday messages with nothing to do in them. {d} is a day word in the past sense, {t} a thing
QUIET = {
    "en": "I'm on my way|reached safely|good night|good morning, have a lovely day|happy birthday! have a great year|congrats on the new job|lol that was hilarious|yesterday's movie was amazing|the food was really good today|thanks a lot for your help|ok|okay, no problem|see you|how are you?|what are you doing?|did you eat?|where are you now?|I'm feeling much better today|it's raining heavily here|the match was so close last night|traffic is terrible today|just finished dinner|nice photo!|I love this song|we had a great time on Sunday|{n} is your OTP. Do not share it with anyone|Use OTP {n} to log in. Valid for 10 minutes|Rs {n} credited to your account XX{m}. Balance Rs {k}|Rs {n} debited from a/c XX{m} at AMAZON|Your order has been shipped and is on the way|Your parcel was delivered today at 2 PM|Your refund of Rs {n} has been processed|Mega sale! Up to 70% off on fashion, ends tonight|Get a personal offer just for you, shop now|Recharge done. Your pack is valid for 28 days|Your ride has arrived|The meeting was good, everyone agreed|The class got cancelled today|No meeting tomorrow, enjoy|The exam went well|Holiday on Friday, college is closed|She said she will come tomorrow|Dad has already left for office|Your weekly screen time was 4 hours|Anil sent you a friend request|The weather will be cloudy tomorrow|You have 3 new followers|Salary credited: Rs {n}|I already told you yesterday|Nothing much, just relaxing|Our team won the finals",
    "hinglish": "kaise ho?|kya haal hai|main theek hoon|good night yaar|khana kha liya|kal ki movie mast thi|aaj bahut garmi hai|main pahunch gaya|raste mein hoon|office se nikal gaya|happy birthday bhai|congrats yaar|haan theek hai|koi baat nahi|bahut maza aaya kal|match dekha kya?|kahan ho tum?|aaj traffic bahut hai|paise aa gaye|thank you bhai|neend aa rahi hai|baarish ho rahi hai yahan|kal chutti hai, maze karo|aaj class cancel ho gayi|meeting achhi rahi|exam achha gaya|wo kal aayega|mummy mandir gayi hai|gaana bahut achha hai|aapke khate mein Rs {n} aaye hain|{n} aapka OTP hai, kisi ko mat batana|sale chal rahi hai, 50% off|kuch nahi bas aise hi|haha sahi hai|photo achhi hai|kal hum ghumne gaye the|aaj mood achha hai",
    "hi": "आप कैसे हैं?|मैं ठीक हूँ|शुभ रात्रि|सुप्रभात|खाना खा लिया|जन्मदिन मुबारक हो|बधाई हो|धन्यवाद|मैं रास्ते में हूँ|आज बहुत गर्मी है|यहाँ बारिश हो रही है|कल बहुत मज़ा आया|मैच बहुत अच्छा था|तुम कहाँ हो?|क्या कर रहे हो?|पैसे मिल गए|हाँ ठीक है|आज क्लास रद्द हो गई|कल छुट्टी है, आराम करो|मीटिंग अच्छी रही|परीक्षा अच्छी गई|वह कल आएगा|माँ मंदिर गई है|गाना बहुत अच्छा है|आपके खाते में ₹{n} आए हैं|₹{n} आपके खाते से निकाले गए|{n} आपका ओटीपी है, किसी से साझा न करें|सेल शुरू, 50% तक की छूट|फोटो बहुत अच्छी है|कुछ नहीं, बस ऐसे ही|आपका पार्सल पहुँच गया है|कल हम घूमने गए थे|नया साल मुबारक हो|अभी ऑफिस से निकला|आज ट्रैफिक बहुत है|नींद आ रही है",
    "tenglish": "ela unnav?|nenu bagunnanu|good night ra|tinnanu|ninna movie chala bagundi|ivala chala enda ga undi|nenu reach ayyanu|dari lo unnanu|office nundi bayaluderanu|happy birthday ra|congrats mama|sare|em parledu|ninna chala enjoy chesam|match chusava?|ekkada unnav?|ivala traffic chala undi|dabbulu vachayi|thanks ra|nidra vastundi|ikkada varsham padutundi|repu selavu, enjoy chey|ivala class cancel ayyindi|meeting bagane jarigindi|exam baga rasanu|vadu repu vastadu|amma gudiki vellindi|paata chala bagundi|mee account lo Rs {n} vachayi|{n} mee OTP, evariki cheppakandi|offer undi 50% taggimpu|em ledu, oorike|haha correct|photo bagundi|ninna memu tirigi vachamu|intlo andaru bagunnara?",
    "te": "ఎలా ఉన్నారు?|నేను బాగున్నాను|శుభ రాత్రి|తిన్నాను|పుట్టినరోజు శుభాకాంక్షలు అన్నా|అభినందనలు|ధన్యవాదాలు|నేను దారిలో ఉన్నాను|ఈ రోజు చాలా ఎండగా ఉంది|ఇక్కడ వర్షం పడుతోంది|నిన్న చాలా సరదాగా గడిచింది|మ్యాచ్ చాలా బాగుంది|ఎక్కడ ఉన్నావు?|ఏం చేస్తున్నావు?|డబ్బులు వచ్చాయి|సరే మంచిది|ఈ రోజు క్లాస్ రద్దయింది|రేపు సెలవు, విశ్రాంతి తీసుకో|మీటింగ్ బాగా జరిగింది|పరీక్ష బాగా రాశాను|అతను రేపు వస్తాడు|అమ్మ గుడికి వెళ్ళింది|పాట చాలా బాగుంది|మీ ఖాతాలో ₹{n} వచ్చాయి|మీ ఖాతా నుండి ₹{n} తీశారు|{n} మీ ఓటీపీ, ఎవరితోనూ పంచుకోవద్దు|ఆఫర్! 50% వరకు తగ్గింపు|ఫోటో చాలా బాగుంది|ఏమీ లేదు, ఊరికే|మీ పార్సిల్ చేరింది|నిన్న మేము తిరిగి వచ్చాము|నూతన సంవత్సర శుభాకాంక్షలు|ఆఫీసు నుండి బయలుదేరాను|ఈ రోజు ట్రాఫిక్ చాలా ఉంది|నిద్ర వస్తోంది|ఇంట్లో అందరూ బాగున్నారా?",
}
BEFORE = {"en": ["yesterday", "this morning", "last night", "on Monday", "already"], "hinglish": ["kal", "aaj subah", "subah hi", "pehle hi"], "hi": ["कल", "आज सुबह", "सुबह ही", "पहले ही"], "tenglish": ["ninna", "ivala udayam", "already", "ninna ratri"], "te": ["నిన్న", "ఈ రోజు ఉదయం", "ఇప్పటికే", "నిన్న రాత్రి"]}
NOTHING = dict(what="", when="", who="", category=P, urgency="Low", confidence=0.0)

def quiet(lang):
    """Nothing to do: small talk, or the same things as in a task but already done."""
    i = LANGS.index(lang); k = R.random()
    if k < .5: s = R.choice(QUIET[lang].split("|")).format(n=R.randint(100, 999999), m=R.randint(1000, 9999), k=R.randint(1000, 90000))
    elif k < .85:
        row = R.choice(THINGS); v = VERBS[row[0]][i]; b, name = R.choice(BEFORE[lang]), row[3 + i]
        s = {"en": R.choice([f"I {v[1]} {name} {b}" if b != "already" else f"I already {v[1]} {name}", f"{title(plain(name))} {v[1]}, all done" if row[0] != "call" else f"I {v[1]} {name}"]), "hinglish": f"{b} {name} {feminine(v[-1], row[2])}", "hi": f"{b} {name} {feminine(v[-1], row[2])}"}.get(lang, f"{b} {name} {v[-1]}")
    else:
        row = R.choice(EVENTS); b, name, f = R.choice(BEFORE[lang]), row[2 + i], int(row[1])
        s = {"en": R.choice([f"{name} went well {b}".replace(" already", ""), f"{name} is over", f"the {name} got cancelled"]), "hinglish": R.choice([f"{name} ho {'gayi' if f else 'gaya'}", f"{name} cancel ho {'gayi' if f else 'gaya'}", f"{b} {name} {'achhi thi' if f else 'achha tha'}"]),
             "hi": R.choice([f"{name} हो {'गई' if f else 'गया'}", f"{name} रद्द हो {'गई' if f else 'गया'}", f"{b} {name} {'अच्छी थी' if f else 'अच्छा था'}"]), "tenglish": R.choice([f"{name} ayipoyindi", f"{name} cancel ayyindi", f"{b} {name} baga jarigindi"]), "te": R.choice([f"{name} అయిపోయింది", f"{name} రద్దయింది", f"{b} {name} బాగా జరిగింది"])}[lang]
    return s + R.choice(["", "", "", "!", " 😊", "..", " 👍"]), NOTHING

def dress(s, lang, d):
    """Sometimes with a sender in front, sometimes the way an email reaches the app."""
    k = R.random(); name = R.choice(NAMES[lang] if lang in ("hi", "te") else NAMES["en"])
    if k < .15: return f"{name}: {s}", d
    if k < .25: return f"Subject: {R.choice(['Update', 'Hello', 'Notice', 'Important', 'Regarding our work', d['what'] or 'Quick note'])}\nFrom: {R.choice(['Ravi', 'Priya', 'Accounts', 'College office'])} <mail@example.com>\n{R.choice(['Hi, ', 'Dear all, ', 'Hello, ', ''])}{s}\n{R.choice(['Regards', 'Thanks', ''])}", d
    return (title(s) if R.random() < .5 else s), d

def tools(count):
    """Questions for the tool picker, and the one line it should answer with."""
    people = [f"{a} {b}".strip() for a in "Ravi Priya Meena Arjun Lakshmi Vikram Neha Rahul Divya Farhan John".split() for b in ("", "Rao", "Naidu", "Gupta", "Iyer", "Khan")]
    senders, t = "Amazon|my bank|Priya|the college|Swiggy|LinkedIn|my manager|IRCTC|Google|the school|Infosys".split("|"), "today|tomorrow|this week|next week|on Monday|on Thursday|this evening|this month|on the 14th".split("|")
    forms = {
        "calendar": ["what's on my calendar {t}", "do I have a meeting {t}", "what events do I have {t}", "is anything scheduled {t}", "when is my next meeting", "show me {t}'s agenda", "am I busy {t}", "what does my schedule look like {t}", "any event {t}?"],
        "reminders": ["what reminders are set {t}", "show me my reminders", "is there a reminder {t}", "which reminders are pending", "what did I ask you to remind me about", "read out my reminders", "do I have a reminder about {x}", "did I set a reminder for {x}", "what do I need to remember {t}", "anything I should remember about {x}"],
        "person_lookup": ["who is {p}", "do you know {p}", "find {p} in my contacts", "what is {p}'s phone number", "do I have a contact called {p}", "who's this {p} person", "give me {p}'s number"],
        "read_mail": ["any mail from {s}", "did {s} send me a mail", "show mails from {s}", "check my inbox", "do I have new mail", "what are my latest mails", "has {s} replied to my mail", "open my inbox", "any unread mail from {s}"],
        "none": ["who wrote the Ramayana", "who won the 2011 cricket world cup", "how many days are in a leap year", "translate good morning to Telugu", "what is photosynthesis", "give me a recipe for dosa", "what is {n} plus {n}", "what is {n} times {n}", "tell me a story", "who invented the telephone", "what is the capital of {c}", "why is the sky blue", "how are you", "write a short poem about {x}", "what does UPI mean", "suggest a name for my dog", "how do I cook rice", "what is the phone number of a fire station in India", "explain gravity simply", "who is the president of {c}", "what makes a good meeting", "how do I make a calendar in Excel"]}
    from eval_set import TOOLS
    held, out = [words(q) for q, _ in TOOLS], {}
    while len(out) < count:
        tool = R.choice(list(forms)); form = R.choice(forms[tool]); person, sender = R.choice(people), R.choice(senders)
        q = form.format(t=R.choice(t), x=R.choice("the rent|my passport|the exam|rain|mangoes|the milk|the electricity bill|the doctor".split("|")), p=person, s=sender, n=R.randint(2, 90), c=R.choice("Japan Brazil Nepal Italy Egypt Canada Kenya".split()))
        if any(len(words(q) & h) >= .75 * len(words(q) | h) for h in held): continue
        d = {"tool": tool}
        if tool == "person_lookup": d["name"] = person
        if tool == "read_mail": d.update(filter=sender if "{s}" in form else "", unread="new" in form or "unread" in form or "any" in form)
        out[q if R.random() < .6 else title(q) + "?"] = json.dumps(d, separators=(",", ":"))
    return [dict(ask=q, reply=r) for q, r in out.items()]

def words(s): return set(re.findall(r"[\w\u0900-\u097f\u0c00-\u0c7f]+", s.lower()))
TESTS = [words(r[1]) for r in ROWS] + [words(r[1]) for r in eval_real.rows()]
def too_close(s):
    w = words(s); return any(len(w & t) >= .6 * len(w | t) for t in TESTS)

CUES = re.compile(r"\b(tom+or+ow|tmr+w?|2mor?o?w?|tonight|tonite|today|due|by|meet\w*|pick|call|submit|remember|forget|before|pay|send|bring|buy|collect|please|pls|plz|kindly|need|must|should|remind\w*|come|expire\w*|recharge|last date|deadline|appointment|class|exam|interview|invited|available|check|let me know|tell|ask|give|get|book|start\w*|go|going|reply|text|wait|see|make|take|do|don't|dont|can u|can you|will|shall)\b", re.I)

def main():
    out, seen = [], set()
    def add(s, d):
        key = s.lower()
        if key in seen or too_close(s): return False
        seen.add(key); out.append(dict(message=s.replace('"', "'"), reply=json.dumps(d, ensure_ascii=False).replace("{", "{ ").replace("}", " }"))); return True
    for lang, n in zip(LANGS, (1300, 1300, 1300, 1300, 1300)):
        for make, count in ((task, int(n * .58)), (quiet, int(n * .42))):
            left, tries = count, 0
            while left and tries < 40 * count:
                text, answer = make(lang); tries += 1; left -= add(*dress(text, lang, answer))
            if left: print(lang, make.__name__, "short of", left)
    held = eval_real.groups(); real = [r for r in load() if r[1] == 0 and r[3] not in held]
    R.shuffle(real); calm = [r[0] for r in real if 8 < len(r[0]) < 300 and not CUES.search(r[0])]
    print("real messages without any cue of a task:", len(calm)); n = sum(add(s.strip(), NOTHING) for s in calm[:900]); print("used", n)
    for s, what, t, category in eval_real.train() * 3: add(*dress(s, "en", dict(what=what, when=t, who="me", category=category, urgency="Medium", confidence=.95) if what else NOTHING))
    out += tools(450); R.shuffle(out); Path(__file__).with_name("train.jsonl").write_text("\n".join(json.dumps(r, ensure_ascii=False) for r in out), encoding="utf8"); print(len(out), "messages")
    Path(__file__).with_name("eval_real.json").write_text(json.dumps(eval_real.rows(), ensure_ascii=False), encoding="utf8")

if __name__ == "__main__": main()
