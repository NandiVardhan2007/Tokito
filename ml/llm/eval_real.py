"""Real messages from the public sets in real_messages.py, labelled by hand: TEST is a second test set (never trained on), TRAIN is for
training. Each is found by how it starts, so the messages themselves are not copied here."""
import functools, re, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent.parent))
W, P, A = "Work", "Personal", "Academic"
TEST = [  # start, words of which one must be in "what", groups of words of which one each must be in "when", category
    ("Team I sent out an email about mandatory", ["course"], [["friday"]], W), ("Beloved Executive", ["file"], [["tomorrow", "2moro"]], P), ("Hey. What happened? U switch off", ["call"], [["tomorrow"]], P),
    ("Kindly make available your exam", ["question"], [["wed", "23"]], A), ("HI BABE U R MOST", ["call"], [["tomorrow"], ["9"]], P), ("Hi Dearie u're invited", ["wine", "dine", "celebration"], [["monday", "28"], ["3"]], P),
    ("TLC FOLLOW UP", ["meeting"], [["sunday", "today"], ["4"]], W), ("Hi di is yijue", ["meet"], [["7"]], P), ("Your plan for Jio no 9019695140 expires on 30-08", ["recharge", "plan", "jio"], [["30"]], P),
    ("Hi Domain renewal", ["domain", "hosting"], [], W), ("Send me yetty's", ["number"], [], P), ("Hi Folake! Pls send me sms", ["password", "sms", "step"], [], P), ("pls kindly change my address", ["address"], [], A),
    ("Hi. I'm sorry i missed your call. Can you pls", ["call"], [], P), ("Gud evening. Pls send me Mtn", ["airt"], [], P), ("Dept meeting tomor at 10am. Kindly come with 1st", ["meeting"], [["tomor"], ["10"]], W),
    ("My mother has doctor appointment", ["appointment", "doctor"], [["1"]], P), ("Morning! Dis is to remind u dat Meeting", ["meeting"], [["today", "2day", "sunday", "16"], ["3"]], W), ("Dear sir/ma You are Invited to PhD", ["seminar"], [["wed", "11"], ["9"]], A),
    ("Pls attend COLPLANT", ["lecture"], [["tomor", "july", "tue"], ["10"]], A), ("Pls kindly submit questions", ["question", "script", "marking"], [["monday"]], A), ("CONGRATS! U ve been selected 4 a Writen", ["test", "interview"], [["tomorrow", "2mrw", "friday", "28"], ["12"]], W),
    ("Dear Subscriber your subscription to Airtel BlackBerry BES", ["reload", "subscription", "airtel", "line"], [["21", "7 day"]], P), ("Good day active citizen there will be", ["meeting", "bod"], [["today"], ["5"]], W), ("Tomarrow i want to got", ["court", "bus"], [["tomorrow"], ["9"]], P),
] + [(s, [], [], P) for s in """Try out today the LOVE|Your holiday packing|Thank you for calling Airtel|There are perks|TODAY is Sorry day|" Good morning, investors|Call 14120 for FREE|While receiving any international|THANX4 TODAY|I'm now keeping up|Hope ur head doesn't|Buy 1, Get 1 FREE|No, but you told me|Guessin you ain't|Hapi bday sis|Show off your Swag|Shoppers Stop First Citizen Preview|EVERYTHING under Rs.599|Tanx I will call u later|Oh, my love, it's soooo|Has today marks|If the market goes up today|Do you know why god|Enjoy the showers|NIBEDITAA PAAL|hi my darlin im on my way|Grab your favs|Thank you. And by the way|Is it your yahoo|Goodmorning, today i am late|Your Acct 3041207489 Has Been Debited with NGN2 000.00 On 02-APR|* Was a nice day|I don't think anyone will like war|The bell for the end|Hi team I will join 20|It's rising so fast|I send the print|Jus finish my lunch|Hey they r not watching|Freedom to Shop Now|Hi, good morning, Saumya|The professor has been|Use 7601138|PAYTM has risen|Lik a flower|Your bill at 3 is|Sorry, in meeting I'll|The stock market saw|Nothing, smsing|Just got up. have""".split("|")]
TRAIN = [  # start, what, when, category
    ("Pls send ur account number to me", "Send account number", "", P), ("Elo blovd! Trst", "Fellowship at St. David's church", "today 12 PM", P), ("On ma way to school. Can you pls", "Send Ashley's number", "", P), ("Pls attend the Inaugural Lecture of Prof. G.N.O.", "Attend inaugural lecture", "tomorrow 2 PM", A),
    ("I ve been calling ur line", "Attend briefing", "tomorrow 9 AM", W), ("Hello! Today at 7:00 PM Lithuanian", "Join seminar", "today 7 PM", A), ("Ds is 2 remind u of d", "Attend programme", "today 5 PM", P), ("REMINDER! 1st GA for", "Attend general assembly", "today 2 PM", P),
    ("Gd day.Sorry for late info", "Attend monthly prayer meeting", "tomorrow 4:30 PM", P), ("K ill drink.pa", "Send SRS model", "", W), ("Dear subscriber your current Airtel Unlimited Blackberry Daily", "Airtel BlackBerry service expires", "11 November", P), ("Remember to ask alex", "Ask Alex about pizza", "", P),
    ("Reminder: departmental meeting to", "Departmental meeting", "16 June 9 AM", W), ("Pls attend the Inaugural Lecture of Prof Olusegun", "Attend inaugural lecture", "19 February 2 PM", A), ("Pls call me", "Call back", "", P), ("Guys please join handover", "Join handover call", "", W), ("Team please join the team", "Join team meeting", "", W),
    ("Hello! Riya Assistant", "Send evening presentation document", "", W), ("Dear Customer your 15 MB", "Use data balance", "3 July", P), ("Get it Right! Take", "Attend fellowship", "tomorrow 4 PM", P), ("Pls bring d cooler", "Bring cooler", "", P), ("Alert! Your Vi Unlimited pack", "Recharge Vi pack", "in 7 days", P),
    ("Pls attend 46th Inaugural", "Attend inaugural lecture", "9 July 2 PM", A), ("Good morning friends. Please be informed that there will be a meeting", "SOCTECH volunteers meeting", "26 October 10 AM", W), ("Dear Sir/Ma u are cordially", "Attend MSc seminar", "18 June 9 AM", A), ("Pls send 200 card", "Send 200 card", "", P),
    ("Hi team please join training", "Join training", "", W), ("Hmm...my uncle", "Buy food", "", P), ("Pls send me dammy's", "Send Dammy's phone number", "", P), ("Pls send me your address", "Send address", "", P), ("Pack on 8089XXX424", "Recharge Airtel pack", "", P),
] + [(s, "", "", P) for s in """Sorry, I'll call later in meeting any|Yeah he got in at 2|Please call me. Text 211|Now you can Buy Airtime|Just finished my meeting|I'm meeting Darren|I wil be leaving by|Please call me. Strengthen|Don't forget though that I love|K I'll be there before 4|Only Last 3 hours|Please call me. Enjoy FREE|Please call me. I Love you|Tell prof or the assistant|Please call me Get MORE|Sorry sir I can't make it|Hi team I'll join late|Hey sexy buns|Yes other major companies|Please call me. Test your|Add my assistant|The stock market has been very tough|Seen before 4|Although it may not be|To enjoy 100% bonus|Gud afternoon ma I wil nt|Sure thing big man|I will be joining late|Please use the OTP code|Hello! Have you chosen your""".split("|")]

def flat(s): return re.sub(r"\s+", " ", s).strip()

@functools.cache
def real():
    from real_messages import load
    return [(flat(t), g) for t, scam, _, g in load() if not scam]

def find(start):
    hit = next(((t, g) for t, g in real() if t.startswith(start)), None)
    assert hit, f"no real message starts with {start!r}"
    return hit

def rows(): return [("real", find(s)[0], w, t, c) for s, w, t, c in TEST]
def groups(): return {find(s)[1] for s, *_ in TEST}
def train(): return [(find(s)[0], w, t, c) for s, w, t, c in TRAIN]
