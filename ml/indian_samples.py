"""Indian scam and everyday messages, written for this project (no personal data). Slots are filled at random,
so a few hundred templates give a few thousand distinct messages. English, Hinglish, Hindi and Telugu."""
import random

BANKS = ["SBI", "HDFC", "ICICI", "Axis", "PNB", "Kotak", "Canara Bank", "Bank of Baroda"]
NAMES = ["Ravi", "Priya", "Anil", "Lakshmi", "Suresh", "Meena", "Kiran", "Sneha"]
SHORTENERS = ["bit.ly/", "tinyurl.com/", "cutt.ly/", "is.gd/"]
LURE_WORDS = ["kyc", "verify", "reward", "update", "refund", "secure", "help", "claim", "bill", "support"]
LURE_TLDS = [".in", ".xyz", ".top", ".co", ".online", ".site", ".info", ".com"]
REAL_SITES = ["https://www.amazon.in/orders/", "https://meet.google.com/", "https://docs.google.com/document/", "https://www.onlinesbi.sbi/",
              "https://uidai.gov.in/", "https://www.flipkart.com/track/", "https://netbanking.hdfcbank.com/", "https://www.tgsouthernpower.org/"]
APPS = ["Swiggy", "Zomato", "Amazon", "Flipkart", "Ola", "Uber", "BookMyShow"]
SOCIAL = ["Instagram", "Facebook", "Snapchat", "WhatsApp", "LinkedIn", "Telegram", "YouTube", "X", "Threads", "ShareChat"]
HANDLES = ["the.real.arun", "pooja_writes", "vikram__k", "nisha.art", "team_falcon", "foodie.hyd", "gym.with.raj", "swathi", "imran_shots", "college_memes"]
TUNES = ["Shreya Ghoshal", "Tum Hi Ho", "Butta Bomma", "Coldplay", "Imagine Dragons", "Kun Faya Kun", "Believer", "Armaan Malik", "Oo Antava", "Perfect", "Yellow", "S. P. Balasubrahmanyam", "Lo-fi beats", "Chaiyya Chaiyya"]
SHARED = ["https://www.instagram.com/p/", "https://youtube.com/shorts/", "https://maps.app.goo.gl/", "https://x.com/i/status/", "https://open.spotify.com/track/", "https://www.linkedin.com/jobs/view/"]

SCAM = [
 "Dear customer your {b} account will be blocked today. Update PAN and KYC now: {u}",
 "{b} ALERT: Rs {a} debited. If not you, call {p} immediately or click {u} to block card",
 "Your electricity connection will be disconnected tonight 9:30 PM due to unpaid bill. Call officer {p} now",
 "Congratulations! You won Rs {a} in lucky draw. Claim your prize by paying processing fee at {u}",
 "URGENT: CBI cyber crime cell. A parcel in your name contains illegal items. You are under digital arrest. Join video call and do not tell anyone",
 "Part time job offer! Earn Rs {a} daily from home. Like YouTube videos and join Telegram group {u}",
 "Your UPI refund of Rs {a} is pending. Scan this QR and enter your UPI PIN to receive money",
 "Download the {b} rewards APK from {u} to redeem Rs {a} cashback before midnight",
 "Customs department: your courier is seized. Pay fine Rs {a} immediately to avoid arrest. Call {p}",
 "Your SIM will be deactivated in 2 hours. Complete Aadhaar verification at {u}",
 "Income tax refund of Rs {a} approved. Submit your bank details at {u} to receive it",
 "Hi {n}, I am your relative in trouble, need Rs {a} urgently on UPI. Please send now, do not call",
 "Work from home, task based income. Send your name and bank account to {p} on WhatsApp to start today",
 "Your {b} credit card reward points worth Rs {a} expire today. Redeem now {u}",
 "Final notice: your PAN will be suspended. Link Aadhaar now {u}",
 "Loan approved Rs {a} without documents. Pay Rs 1,500 processing fee to {p} to release the amount",
 "Electricity bill not paid. Power will be cut tonight. Contact {p} and download the support app",
 "Dear {n}, your {a} prize from KBC lottery is ready. WhatsApp {p} with your OTP to claim",
 "आपका {b} खाता आज बंद हो जाएगा। KYC अपडेट करें {u}",
 "बधाई हो! आपने Rs {a} का इनाम जीता है। इनाम पाने के लिए अभी {u} पर क्लिक करें",
 "आपका बिजली कनेक्शन आज रात कट जाएगा। तुरंत {p} पर कॉल करें",
 "आपके नाम पर पार्सल में नशीला पदार्थ मिला है। डिजिटल अरेस्ट से बचने के लिए तुरंत पैसे भेजें",
 "Aapka {b} account block ho jayega, abhi KYC update karein {u}",
 "Mubarak ho! Aapne Rs {a} jeete hain, claim karne ke liye OTP bhejiye {p} par",
 "మీ {b} ఖాతా ఈ రోజు బ్లాక్ అవుతుంది. వెంటనే KYC అప్‌డేట్ చేయండి {u}",
 "అభినందనలు! మీరు Rs {a} బహుమతి గెలుచుకున్నారు. క్లెయిమ్ చేయడానికి {u} క్లిక్ చేయండి",
 "మీ విద్యుత్ కనెక్షన్ ఈ రాత్రి కట్ అవుతుంది. వెంటనే {p} కు కాల్ చేయండి",
 "మీ పేరు మీద పార్సెల్‌లో అక్రమ వస్తువులు దొరికాయి. అరెస్ట్ తప్పించుకోవడానికి వెంటనే డబ్బు పంపండి",
 "Aadhaar update pending. Your mobile number will be blocked in 24 hours. Verify at {u}",
 "TRAI notice: illegal activity found on your number {p}. Your SIM will be disconnected. Press 1 to talk to the officer",
 "FedEx: your package is held at customs. Pay Rs {a} clearance fee at {u} to release it",
 "Dear {n}, you have a pending {b} credit card limit upgrade of Rs {a}. Click {u} and enter your card number to accept",
 "Your Amazon order of Rs {a} is confirmed. If you did not order, cancel here {u}",
 "Congratulations {n}! Selected for work from home data entry, Rs {a} per day. Message {p} on WhatsApp now",
 "{b} account debited Rs {a} via UPI. Not you? Share OTP with our agent on {p} to reverse the payment",
 "Gas subsidy of Rs {a} is credited to your account. Claim now, offer ends today: {u}",
 "Police notice: case registered against your Aadhaar for money laundering. Contact {p} to avoid arrest, do not inform family",
 "Your PM Kisan installment of Rs {a} is blocked. Update bank details at {u} to receive it",
 "Free recharge of Rs {a} for all Jio users. Click {u} before midnight to claim",
 "Hi, I am calling from {b} customer care. Your debit card is blocked. Share the 6 digit code sent to you to unblock it",
 "Your electricity meter KYC is expired. Bill will be cut tonight. Install the app from {u} and pay Rs {a} now",
 "Investment tip: double your money in 7 days with our crypto group. Join {u}, limited seats, guaranteed returns",
 "Scan and pay Rs 1 to confirm your delivery address, then you will receive Rs {a} cashback {u}",
 "ఆధార్ అప్‌డేట్ పెండింగ్‌లో ఉంది. 24 గంటల్లో మీ నంబర్ బ్లాక్ అవుతుంది. {u} లో వెరిఫై చేయండి",
 "మీ {b} క్రెడిట్ కార్డ్ పాయింట్లు ఈ రోజు ముగుస్తాయి. రీడీమ్ చేయడానికి {u} క్లిక్ చేయండి",
 "మీ పార్సెల్ కస్టమ్స్‌లో ఆగిపోయింది. క్లియరెన్స్ ఫీజు Rs {a} వెంటనే చెల్లించండి {u}",
 "आपका आधार अपडेट लंबित है। 24 घंटे में नंबर बंद हो जाएगा। {u} पर सत्यापित करें",
 "पुलिस नोटिस: आपके आधार पर केस दर्ज है। गिरफ्तारी से बचने के लिए {p} पर संपर्क करें, परिवार को न बताएं",
 "आपके {b} खाते से Rs {a} कटे हैं। वापस पाने के लिए OTP {p} पर बताएं",
 "Aapka SIM band hone wala hai, abhi KYC karein {u}",
 "Lottery lagi hai Rs {a} ki, paisa pane ke liye pehle Rs 500 fee bhejein {p}",
 "Daily income Rs {a} for simple mobile work. No interview. Contact on Telegram {u}",
 "Hiring now: rate hotels online and earn Rs {a} every day. Training free, message {p}",
 "Your vehicle has an unpaid challan of Rs {a}. Install RTO.apk from {u} to pay",
 "e-Challan notice: pay Rs {a} today at {u} or your licence will be cancelled",
 "India Post: your parcel could not be delivered, address incomplete. Update it at {u} within 12 hours",
 "Your package is on hold. Pay a small redelivery charge at {u}",
 "Customs has stopped your shipment. Settle the duty at {u} or it will be destroyed",
 "Your FASTag will be blacklisted. Complete KYC at {u}",
 "Your {b} net banking is locked. Unlock it at {u} using your user ID and password",
 "Your WhatsApp account will be closed. Send us the verification code to keep it",
 "You are chosen for a free gift from {app}. Pay only the delivery fee at {u}",
 "ट्रैफिक चालान बकाया है। तुरंत {u} पर भुगतान करें वरना केस होगा",
 "घर बैठे रोज़ Rs {a} कमाएँ। अभी {p} पर संदेश भेजें",
 "ఇంటి నుండి రోజుకు Rs {a} సంపాదించండి. వెంటనే {p} కు మెసేజ్ చేయండి",
 "Ghar baithe Rs {a} roz kamaye, abhi {p} par WhatsApp karein",
]

HAM = [
 "Hi {n}, are we meeting at 6 pm today? Let me know.",
 "Your {b} account XX{d} is credited with Rs {a}. Available balance updated. Never share OTP with anyone.",
 "Your OTP for {app} login is {d}. Do not share it with anyone. Valid for 10 minutes.",
 "Your {app} order is out for delivery and will arrive by 8 pm.",
 "Reminder: electricity bill due on the 25th. Pay from the official app or office counter.",
 "Meeting moved to 3 pm tomorrow. Please bring the project report.",
 "Happy birthday {n}! Have a great year ahead.",
 "Thanks for your payment of Rs {a}. Your receipt is attached in the app.",
 "Can you send me the notes from yesterday's class? Exam is next week.",
 "Dinner at home tonight, mom made biryani. Come early.",
 "Your appointment with the doctor is confirmed for Monday 10:30 am.",
 "Train 12727 is on time. Platform 3. Have a safe journey.",
 "Hey {n}, did you finish the assignment? Submission is Friday.",
 "Your {app} ride is arriving in 3 minutes. Driver will call you.",
 "Mess bill for this month is Rs {a}. Please pay at the hostel office by Friday.",
 "Lecture rescheduled to Room 204 at 11 am. Attendance is compulsory.",
 "Your electricity bill for November is Rs {a}. Last date is 30th. Pay at the official website.",
 "Call me when you are free, nothing urgent.",
 "Order confirmed. Your {app} delivery partner will reach you in 20 minutes.",
 "Salary credited Rs {a} to your {b} account. Thank you for banking with us.",
 "ఈ రోజు సాయంత్రం 6 గంటలకు కలుద్దామా? చెప్పండి.",
 "మీ ఆర్డర్ రేపు ఉదయం డెలివరీ అవుతుంది.",
 "నాన్నకు ఫోన్ చేయండి, ఇంటికి వచ్చే సమయం చెప్పండి.",
 "कल शाम 6 बजे मिलते हैं, ठीक है?",
 "आपका ऑर्डर आज शाम तक पहुँच जाएगा।",
 "माँ ने खाना बनाया है, जल्दी घर आ जाओ।",
 "Kal college mein milte hain, notes le aana.",
 "Bhai aaj shaam ko cricket khelne chalna hai kya?",
 "Your {b} statement for this month is ready. View it in the {b} app. We never ask for your PIN or OTP.",
 "Your {b} savings account statement for November is ready. Open the {b} app to view it.",
 "Parent teacher meeting is on Saturday at 10 am. Please attend.",
 "Your {app} order #{d} has been delivered. Rate your experience in the app.",
 "Class test on Monday, chapters 4 and 5. Revise the formulas.",
 "Reminder: your appointment at the clinic is tomorrow at 5 pm.",
 "OTP {d} is for your {app} login. Never share this code. Team {app}",
 "Your mobile recharge of Rs {a} was successful. Thank you.",
 "Mom: please buy milk and bread on your way home.",
 "Flight AI 506 boarding starts at 6:15 pm from gate 12.",
 "Rent for this month is due on the 5th. I will transfer it tomorrow.",
 "Team lunch at 1 pm on Friday, the new restaurant near the office.",
 "Water supply will be off tomorrow from 9 am to 12 pm for maintenance.",
 "Your library book is due on Thursday. Please return or renew it.",
 "Anna, can you share the notes for the DBMS lab?",
 "Your gas cylinder booking is confirmed and will be delivered within 2 days.",
 "Happy Diwali to you and your family, wishing you a bright year!",
 "Exam hall tickets are available on the college portal from tomorrow.",
 "రేపు ఉదయం 9 గంటలకు ఆఫీసులో కలుద్దాం, ఆలస్యం చేయకండి.",
 "మీ {app} ఆర్డర్ డెలివరీ అయింది. ధన్యవాదాలు.",
 "అమ్మ ఫోన్ చేసింది, సాయంత్రం త్వరగా ఇంటికి రా.",
 "कल सुबह 9 बजे ऑफिस में मिलते हैं, देर मत करना।",
 "आपका {app} ऑर्डर डिलीवर हो गया है। धन्यवाद।",
 "पापा का फ़ोन आया था, शाम को जल्दी घर आ जाना।",
 "Bhai kal exam hai, notes bhej de please.",
 # Normal messages that carry a link, a phone number or bank words, so none of those alone means "scam".
 "Track your {app} order here: {g}",
 "Your {b} monthly statement is ready. View it at {g}",
 "Call {p} if you cannot find the house, I am at the gate",
 "New number {p}, please save it. {n}",
 "Join today's class on Google Meet {g}",
 "Pay your electricity bill of Rs {a} at {g} before the due date",
 "Plumber's number is {p}. He can come tomorrow at 11",
 "Here is the project doc {g}, please review before the meeting",
 "Dear customer, Rs {a} debited from your {b} account XX{d} by UPI. If not done by you, call the number on your card.",
 "Your {b} KYC is complete. No action is needed from you.",
 "Your Aadhaar update request {d} is approved. Download it from the official site {g}",
 "Delivery agent {n} will reach you today. Contact {p}",
 "आपका बिजली बिल Rs {a} है। अंतिम तिथि 25 है। {g} पर भुगतान करें",
 "మీ {b} ఖాతా నుండి Rs {a} డెబిట్ అయింది. బ్యాలెన్స్ యాప్‌లో చూడండి",
 "{n} ka number hai {p}, usse baat kar lena",
 "Interview scheduled on Monday 11 am. Join at {g}. HR {n}",
 "Your refund of Rs {a} from {app} has been credited to your {b} account.",
 # Everyday alerts and chats the first version wrongly flagged: bank debits, tickets, recharges, shared numbers.
 "{b}: Rs {a} spent on card ending {d} at {app}. If this was not you, call the number on the back of your card.",
 "A/c X{d} debited by Rs {a} on 14Nov, trf to {n}. Ref {d}. If not done by you, SMS BLOCK to {p} -{b}",
 "INR {a} withdrawn from {b} ATM. Avl bal INR {a}. Not you? Report at the branch or on the helpline 1800{d}",
 "Rs {a} sent to {n} via UPI from {b}. UPI Ref {p}",
 "You have received Rs {a} from {n} in your {b} account",
 "{b} EMI of Rs {a} for your loan is due on 5th. Please keep enough balance in your account.",
 "FD of Rs {a} opened with {b}. View details in net banking.",
 "PNR {p}, coach B2, seat 41, departs 21:05. Chart prepared. Wish you a pleasant journey.",
 "Your bus ticket is booked. Seat 14, boarding 9:30 pm at Ameerpet. Conductor {p}",
 "Web check-in is open for your flight tomorrow. Booking reference {d}.",
 "Your pack is valid till 12 Feb. Recharge from the official app to continue your services.",
 "You have used 90% of your daily data. Your balance is Rs {a}.",
 "Airtel: recharge of Rs {a} successful for {p}. Validity 28 days.",
 "My other number is {p}, use this one from tomorrow",
 "Ring me at {p} after class",
 "{n} here, this is my new number {p}",
 "Please call {p} and ask for the room key",
 "Doctor's clinic number {p}, timings 10 to 1",
 "Electrician {n} {p}. Ask him to come in the evening",
 "Your cab KA05 {d} is here. Driver {n}, {p}. OTP {d}",
 "Your parcel will be delivered today by {n}. Share OTP {d} only after you receive it.",
 "Your property tax of Rs {a} for this year is due. Pay at the municipal office or official site.",
 "School fee of Rs {a} is due by the 10th. Pay at the office counter.",
 "Your gas refill booked, ref {d}. Pay Rs {a} on delivery.",
 "Sale starts tomorrow on {app}. Up to 50% off on shoes. T&C apply.",
 "Have you seen this? {g}",
 "Slides are here {g} see you at 4",
 "Your team is registered for the hackathon. Team ID {d}. Reporting time 8:30 am.",
 "Your exam result is out. Check it on the college website with your roll number.",
 "ok", "Yes, on my way", "Good night, talk tomorrow", "Where are you now?", "Thank you so much {n}",
 "फिर मिलेंगे", "आज नहीं, परसों मिलेंगे", "ठीक है, मैं आ रहा हूँ", "तुम कहाँ हो?", "घर पहुँचकर फोन करना", "मेरा नया नंबर {p} है",
 "आपके {b} खाते से Rs {a} डेबिट हुए। शेष राशि ऐप में देखें।", "शुभ रात्रि, कल बात करते हैं",
 "సరే, నేను వస్తున్నాను", "ఎక్కడ ఉన్నావు?", "నా కొత్త నంబర్ {p}", "ఇంటికి వెళ్ళాక ఫోన్ చెయ్యి", "శుభరాత్రి, రేపు మాట్లాడుదాం",
 "Main nikal gaya hoon, 10 minute mein pahunchunga", "Paise bhej diye Rs {a}, check kar lena", "Nenu bayaluderanu, 10 nimishallo vastanu",
 "Sent Rs {a} from {b} A/C *{d} to {app}. Ref {p}. Not you? Call 1800{d}",
 "Dear customer, a/c no. XX{d} is debited for Rs {a} at {app}. Not you? Call 1860{d} -{b}",
 "Alert: Rs {a} debited from A/c XX{d} for {app} autopay. Not you? Call 1800{d}",
 "Your {b} card XX{d} was used for Rs {a} at {app}. Not you? SMS BLOCK {d}",
 "{b}: Rs {a} credited to a/c XX{d} on 03-Dec by {n}. Avl bal Rs {a}",
 "Your prepaid pack ends on 9 Feb. Recharge with Rs {a} in the official app.",
 "{b} credit card statement: total due Rs {a}, due date 14 Feb. Pay in the {b} app.",
 "कब तक आओगे?", "आज छुट्टी है", "बाज़ार से फल ले आना", "कल परीक्षा है, जल्दी सो जाओ", "मैं आज कॉलेज नहीं जा रहा हूँ", "बुखार है, आज नहीं आ पाऊँगा", "मिलते हैं शाम को", "खाना खा लिया क्या?",
 "ఏం చేస్తున్నావు?", "ఈ రోజు సెలవు", "కూరగాయలు తీసుకురా", "నాకు జ్వరం వచ్చింది, రాలేను", "అన్నం తిన్నావా?",
 "Kab tak aaoge?", "Khana kha liya kya?", "Aaj chhutti hai, ghar pe hoon", "Kya kar rahe ho?", "Tum log kahan ho, main wait kar raha hoon", "Ekkada unnavu? Tondaraga ra", "Em chestunnav?",
]

# What apps say about themselves. No SMS collection has these, and without them the model called "2 new messages" a scam.
APP_ALERTS = [
 "{w} liked your photo.", "{w} and {c} others liked your reel.", "{w} commented: so beautiful!", "{w} mentioned you in a comment.", "{w} sent you a message.",
 "{w} requested to follow you.", "{w} just posted a photo.", "{w} added to their story.", "{w} sent a reel.", "{w} liked your comment: haha true",
 "You have {c} new followers", "Your post got {c}+ likes", "{c} new likes on your photo", "You have {c} unread messages", "{c} unread chats", "{c} new notifications from {so}",
 "{c} people liked your story", "See what {w} has been sharing on {so}", "Suggested for you: {w}", "{w}, {n} and {c} others are on {so}", "{n} reacted 😂 to your photo", "{n} reacted to your story",
 "{n} sent you a friend request", "{n} posted in Hyderabad Foodies", "{n} is typing…", "{n} joined {so}", "You have {c} new connection invitations on LinkedIn", "{n} congratulated you on your new role",
 "Your profile was viewed {c} times", "{c} missed voice calls", "Missed video call from {n}", "Ongoing voice call", "{n} is calling", "GIF", "Video", "Audio", "Document", "Contact: {n}", "Poll: Where should we go on Sunday?",
 "{n} left the group", "{n} added you to a group", "{c} new messages from {n}", "Checking for new messages", "Finished backup", "Restoring media, {c}% done",
 "We noticed a login from a device you don't usually use. Was it you?", "New login to your {so} account from Hyderabad, India", "New login on {so}: Windows, Chrome", "Your {so} password has been changed.",
 "{d} is your {so} login code.", "{d} is your verification code for {app}", "Your {app} code is {d}. Don't share it with anyone.", "Tap to confirm it's you signing in to {so}",
 "{s}", "{s} - {s}", "{s} • {s}", "Now playing {s}", "{s}, {s}", "New album from {s}", "New music from {s} is out", "Your mix is ready: {s} and more", "{s} is going live on {so}", "{w} uploaded: {s} cover", "Recommended: {s} (Official Video)",
 "Updating {c} apps", "{app} was updated", "System update downloaded", "Battery at {c}%", "Battery saver is on", "Charging, {c} min until full", "Phone fully charged. Unplug the charger", "Bluetooth connected", "Connected to home Wi-Fi",
 "Mobile hotspot is on", "USB for file transfer", "USB charging this device", "Developer options are on", "Screen recording saved", "Download finished", "Downloading update, {c}%", "{c} files received", "Phone storage is almost full", "Uploading {c} photos", "New memories: this week in {c} photos",
 "Flat Rs {a} off on your first order on {app}. Order now!", "Get {c}% off up to ₹{c}0 on {app}. Use code YUM{c}", "Free delivery today on {app}. What are you having?", "Lunch time! {app} has {c}% off near you", "Last few hours! The {app} sale ends tonight",
 "You left something in your cart. Checkout before it sells out", "The price of an item you saved went down to ₹{a}", "Deals you can't miss: shirts from ₹{c}9", "Hurry, only {c} left in stock", "Win cashback up to ₹{c}0 on your next order", "You've earned a reward! Scratch to see what you got", "Your {app} coupon expires tonight",
 "Your order is on the way. {n} will deliver it in {c} minutes", "{n} is at your door with your order", "Your {app} order was cancelled and ₹{a} will be refunded", "Rate your last order on {app}", "Trip finished. Total ₹{a}. Thanks for riding, {n}",
 "You received ₹{a} from {n}", "{n} paid you ₹{a}", "₹{a} sent to {n}", "₹{a} paid to Lakshmi Medicals", "Payment of ₹{a} to {app} is complete", "{n} has requested ₹{a} from you", "Cashback of ₹{c} added to your wallet", "Autopay of ₹{a} for {app} is set for tomorrow", "₹{a} was debited for your {app} subscription",
 "Your monthly credit report is ready", "Nifty ends {c} points lower", "TCS shares gain {c}% today", "Gold price today: ₹{a} for 10 grams", "Your SIP of ₹{a} was processed",
 "Weather alert: thunderstorm likely this evening", "{c}° and sunny", "OUT! Kohli gone for {c}", "FOUR! IND {c}/2 after 9 overs", "Chennai beat Mumbai by {c} runs", "Full time: Chelsea 2-1 Arsenal",
 "News: two held for online fraud in Hyderabad", "Court sends former officer to jail in bribe case", "Scam alert: police warn of fake courier calls", "Government raises pension to Rs {a} a month", "Petrol price cut by Rs {c}", "Today's top headlines for you",
 "Keep your {c} day streak! Do a lesson now", "We miss you! Come back for a quick lesson", "Goal reached: {c} minutes of exercise", "You slept 7 h {c} min", "Your lives are full again!", "Your troops are ready for battle!", "Collect your free spins now", "Daily bonus is waiting for you", "{n} beat your high score",
 "New season out now. Watch it on {app}", "Because you watched Mirzapur", "{w} posted a new video", "Live now: {w}", "{w} replied: same here bro", "Trending in India: {s}",
 "{c} new jobs for you: Java Developer", "A recruiter viewed your profile", "Your resume was downloaded by {app}", "{n} turned in Assignment {c}", "New material: Unit {c} notes", "Quiz {c} is due tonight", "Your grade was posted",
 "{n} requested your review on #{c}", "Build #{d} passed", "Workflow run cancelled", "Standup in {c} minutes", "{n} invited you to edit a document", "{n} commented on Project plan", "Event now: Dentist",
 "Look at this {l}", "{n} shared a link {l}", "😂😂 {l}", "Song of the day {l}", "I am here {l}", "Apply here if interested {l}", "Read today's newsletter: what changed in tech this week {l}",
 "Save my new number {p}", "Call {p} once you reach the gate", "{n}'s contact {p}", "Arriving by 6 pm. Delivery partner {n}, {p}", "We will never ask for your OTP or PIN. Stay alert.", "Keep your UPI PIN secret. {b} never asks for it",
 "Walk straight for {c} m", "You have arrived", "Timer is done", "Alarm set for 6:{c}", "Location sharing is on", "{c} photos backed up",
 "Aapke {c} naye message hain", "{n} ne aapke reel par comment kiya", "Aaj {c}% OFF, abhi order karein {app} par", "Bhai photo mast hai", "Kal match dekhne aa raha hai kya?", "{n} mee post ki comment chesaru", "Meeku {c} kotha messages vachayi", "Super ra, chala bagundi video",
 "आपके {c} नए फ़ॉलोअर हैं", "{n} ने आपको संदेश भेजा", "आपका ऑर्डर रास्ते में है, {c} मिनट में पहुँचेगा", "₹{a} {n} से मिले", "आज {c}% की छूट, {app} पर ऑर्डर करें",
 "మీకు {c} కొత్త ఫాలోవర్లు వచ్చారు", "{n} మీకు సందేశం పంపారు", "మీ ఫుడ్ {c} నిమిషాల్లో వస్తుంది", "₹{a} {n} నుండి అందాయి", "ఈ రోజు {app} లో {c}% తగ్గింపు",
]

# Scams as they arrive in chats and social apps.
APP_SCAMS = [
 "{so} support: your page breaks our rules and will be removed today. Object here {u}", "Your {so} account is reported. Confirm your login at {u} or lose it", "Get the verified badge for {so}. Sign in at {u}",
 "omg look what they posted about you {u}", "Please vote for my sister in this contest, sign in with {so} {u}", "Hey, is this your photo? {u}", "We love your profile! Become our collab partner, pay only Rs {c}9 delivery {u}",
 "I made Rs {a} this week from forex. Ask my mentor how, WhatsApp {p}", "Hello dear, you are lucky. Invest Rs {a} and get double by evening. Contact {p}", "Get {c}000 followers free, login at {u}",
 "Dad, my phone broke. I am using this number {p}, send Rs {a} fast by UPI please", "Hi it's {n}, stuck at the hospital. Transfer Rs {a} to {p} now, I will return it tomorrow",
 "Rs {a} is waiting for you. Type your UPI PIN to get it in your account", "Accept this request and enter UPI PIN to receive Rs {a}", "Traffic fine pending. Get the app Challan.apk at {u} and pay", "Wedding invitation: open Invitation.apk {u}",
 "Madam, I am speaking from {b} head office. Your card will stop working, tell me the OTP that came now", "Sir your {b} card is blocked. Read me the OTP and CVV to start it again",
 "Your subscription payment did not go through. Enter card details at {u} to continue", "Congratulations, you are our {c}th visitor! Take your free phone at {u}", "Rate products from home and get Rs {a} every day, text {p}", "Roz Rs {a} kamao mobile se, {p} par message karo", "Intlo undi rojuki Rs {a} sampadinchandi, {p} ki message cheyandi",
 "Mee {b} card block ayyindi, OTP cheppandi", "Mee SIM ee roju aagipothundi, KYC kosam {u} open cheyandi", "आपका {so} अकाउंट बंद होने वाला है, यहाँ लॉगिन करें {u}", "మీ {so} ఖాతా తొలగించబడుతుంది, ఇక్కడ లాగిన్ అవ్వండి {u}",
]
HAM += APP_ALERTS
SCAM += APP_SCAMS

def _token(r, n):
    return "".join(r.choice("abcdefghijklmnopqrstuvwxyz0123456789") for _ in range(n))

def _lure(r):
    if r.random() < 0.4:
        return r.choice(SHORTENERS) + _token(r, 6)
    return r.choice(LURE_WORDS) + r.choice(["-", ""]) + _token(r, r.randint(3, 6)) + r.choice(LURE_TLDS) + "/" + _token(r, 4)

def _fill(t, r):
    """Every link and number is random: a fixed list would let the model memorise it and score 100%."""
    return (t.replace("{b}", r.choice(BANKS)).replace("{a}", f"{r.randint(100, 99999):,}").replace("{p}", str(r.randint(6 * 10**9, 10**10 - 1)))
             .replace("{u}", _lure(r)).replace("{g}", r.choice(REAL_SITES) + _token(r, 6)).replace("{n}", r.choice(NAMES)).replace("{app}", r.choice(APPS))
             .replace("{d}", str(r.randint(1000, 999999))).replace("{c}", str(r.randint(1, 99))).replace("{so}", r.choice(SOCIAL)).replace("{w}", r.choice(HANDLES))
             .replace("{s}", r.choice(TUNES), 1).replace("{s}", r.choice(TUNES)).replace("{l}", r.choice(SHARED) + _token(r, 8)))

def generate(per_template=40, seed=7):
    """Returns [(text, label, template_id)]: label 1 for scam. The template id lets training hold whole
    templates out, so the test set never contains a rewording of something the model trained on."""
    r = random.Random(seed)
    out = []
    for i, t in enumerate(SCAM):
        out += [(m, 1, i) for m in sorted({_fill(t, r) for _ in range(per_template)})]
    for j, t in enumerate(HAM):
        out += [(m, 0, 1000 + j) for m in sorted({_fill(t, r) for _ in range(per_template)})]
    return out
