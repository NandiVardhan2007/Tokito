"""Tokenizers shared (byte for byte) with the Android app: app/src/main/java/.../ml/PhishModel.kt.
Both turn text into hashed n-gram ids so the TFLite model needs no vocabulary file."""
import regex as re  # knows \p{L}, which the app's patterns use

URL_BUCKETS, URL_LEN = 65536, 448
MSG_BUCKETS, MSG_LEN = 16384, 384

def fnv1a(data: bytes) -> int:
    h = 0x811C9DC5
    for b in data:
        h = ((h ^ b) * 0x01000193) & 0xFFFFFFFF
    return h

def url_tokens(url: str):
    """Pieces of the host (3 to 5 letters) and of the path (3 and 4), the domain itself, and the shape of the address.
    http or https is left out on purpose: the rules in LinkScanner already judge that."""
    s = re.sub(r"^https?://", "", url.strip().lower())
    cut = min((s.find(c) for c in "/?#" if c in s), default=len(s))
    host, rest = s[:cut].rsplit("@", 1)[-1].split(":")[0].removeprefix("www.")[:60], s[cut:].rstrip("/")[:120]
    labels, framed = host.split("."), "^" + host + "$"
    out = ["h" + framed[i:i + n] for n in (3, 4, 5) for i in range(len(framed) - n + 1)]
    out += ["p" + rest[i:i + n] for n in (3, 4) for i in range(len(rest) - n + 1)]
    out += ["t" + labels[-1], "d" + ".".join(labels[-2:]), "e" + ".".join(labels[-3:])]
    out += ["xl%d" % min(len(host) // 5, 9), "xd%d" % min(sum(c in "0123456789" for c in host), 9), "xh%d" % min(host.count("-"), 5),
            "xs%d" % min(len(labels), 6), "xp%d" % min(rest.count("/"), 8), "xr%d" % min(len(rest) // 12, 10), "xq%d" % ("?" in rest)]
    return out

def url_ids(url: str):
    ids = [fnv1a(g.encode("utf-8")) % URL_BUCKETS + 1 for g in url_tokens(url)][:URL_LEN]
    return ids + [0] * (URL_LEN - len(ids))

CHARS, CHAR_LEN = 96, 160

def url_chars(url: str):
    """The address as letter numbers: host without www., then the path. 1 to 94 are the printable ASCII characters, 95 is any other."""
    s = re.sub(r"^https?://", "", url.strip().lower()).removeprefix("www.").rstrip("/")[:CHAR_LEN]
    return [ord(c) - 32 if 33 <= ord(c) <= 126 else 95 for c in s] + [0] * (CHAR_LEN - len(s))

_WORD = re.compile(r"[a-z0-9\u0900-\u097f\u0c00-\u0c7f]+")

def msg_ids(text: str):
    # Digits become 0, so the model learns "a phone number", never one particular number.
    words = _WORD.findall(re.sub(r"[0-9]", "0", text.lower()[:600]))
    grams = words + [words[i] + " " + words[i + 1] for i in range(len(words) - 1)]
    # Pieces of longer words, so inflected Hindi and Telugu and misspelt lures still match.
    grams += ["~" + w[i:i + 4] for w in words if len(w) > 4 for i in range(len(w) - 3)]
    ids = [fnv1a(g.encode("utf-8")) % MSG_BUCKETS + 1 for g in grams][:MSG_LEN]
    return ids + [0] * (MSG_LEN - len(ids))

# The app's SecondSign and the patterns of its TraceExtractor and LinkScanner, copied as they are.
_ANY = [re.compile(p) for p in (r"""\p{Nd}(?:[\s-]?\p{Nd}){7,}""", r"""(?i)\b(?:https?://|www\.)[^\s<>"')\]]+""", r"""(?i)[a-z0-9-]\.[a-z]{2,}/\w""",
    r"""(?<![\w@./-])(?:[a-zA-Z0-9](?:[a-zA-Z0-9-]*[a-zA-Z0-9])?\.)+(?:com|in|co|org|net|info|xyz|top|online|site|shop|club|live|app|link|click|icu|vip|ly|gl|gd|cc|tk|ml|ga|cf|gq|buzz|store|web|dev|io|biz|example)(?![\w@-]|\.\w)(?:[/?][^\s<>"')\]]*)?""")]
_UPI = re.compile(r"""(?<![\w.@-])([a-z0-9][\w.-]+@[a-z][a-z0-9]+)(?![\w@-]|\.\w)""")
_SECRET = re.compile(r"""(?i)(?<![a-z])(?:otp|pin|cvv|password)(?![a-z])|ओटीपी|सीवीवी|पासवर्ड|(?<![\p{L}\p{M}])पिन(?![\p{L}\p{M}])|ఓటీపీ|ఓటిపి|సీవీవీ|పాస్\u200c?వర్డ్|(?<![\p{L}\p{M}])పిన్(?![\p{L}\p{M}])""")
_MONEY = re.compile(r"""(?i)₹|(?<![a-z])(?:rs|inr)(?![a-z])|रुपय|रुपए|(?<![\p{L}\p{M}])रु(?![\p{L}\p{M}])|पैसे|पैसा|फीस|फ़ीस|शुल्क|जुर्माना|డబ్బు|రూపాయ|(?<![\p{L}\p{M}])రూ(?![\p{L}\p{M}])|ఫీజు|రుసుము|జరిమానా""")
_PAY = re.compile(r"""(?i)(?<![a-z])(?:pay|send|transfer)(?![a-z])|भेज|भुगतान|जमा कर|ट्रांसफर|చెల్లించ|పంపం|పంపు|పంపించ|ట్రాన్స్\u200c?ఫర్""")
_CODE = re.compile(r"""(?i)(?<![a-z])(?:otp|pin|cvv|password|code)(?![a-z])""")
_ASK = re.compile(r"""(?i)(?<![a-z])(?<!not |never |n't |n’t )(?:pay|send|transfer|tell|share|give|enter|type|read|confirm|reply|scan|claim|redeem|invest|deposit|install|download|click|join|contact|call|message|earn|batao|bataye|bhej\w*|kamao|kamaye|cheppandi|cheppu|pampandi|pampu)(?![a-z])""")
_THREAT = re.compile(r"""(?i)(?<![a-z])(?:kyc|arrest|lottery|prize|bank details|(?:your|aapka|aapki|mee)(?![a-z]).{0,60}(?<![a-z])(?:block|blocked|suspended|deactivated|disconnected|band ho))(?![a-z])""")

def worth_judging(text: str) -> bool:
    """The app asks the model only about a message that wants something from the reader."""
    if any(p.search(text) for p in _ANY) or _UPI.search(text.lower()): return True
    if _THREAT.search(text) or (_ASK.search(text) and (_MONEY.search(text) or _CODE.search(text))): return True
    indian = any("\u0900" <= c <= "\u097f" or "\u0c00" <= c <= "\u0c7f" for c in text)  # also when mixed with English words
    return bool(indian and (_SECRET.search(text) or (_MONEY.search(text) and _PAY.search(text))))
