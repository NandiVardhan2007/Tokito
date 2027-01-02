"""Tokenizers shared (byte for byte) with the Android app: app/src/main/java/.../ml/PhishModel.kt.
Both turn text into hashed pieces, so neither model needs a vocabulary file."""
from pathlib import Path
import regex as re  # knows \p{Nd}, as the app's patterns do

URL_BUCKETS = 1 << 20
MSG_BUCKETS = 1 << 18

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

def url_counts(url: str) -> dict:
    return {fnv1a(t.encode("utf-8")) % URL_BUCKETS: 1 for t in url_tokens(url)}

_WORD = re.compile(r"[a-z0-9\u0900-\u097f\u0c00-\u0c7f]+")

# The patterns of the app's TraceExtractor and LinkScanner, copied as they are.
_URL = re.compile(r"""(?i)\b(?:https?://|www\.)[^\s<>"')\]]+""")
_BARE = re.compile(r"""(?<![\w@./-])(?:[a-zA-Z0-9](?:[a-zA-Z0-9-]*[a-zA-Z0-9])?\.)+(?:com|in|co|org|net|info|xyz|top|online|site|shop|club|live|app|link|click|icu|vip|ly|gl|gd|cc|tk|ml|ga|cf|gq|buzz|store|web|dev|io|biz|example)(?![\w@-]|\.\w)(?:[/?][^\s<>"')\]]*)?""")
_PHONE = re.compile(r"""(?<![\d.])(?:\+91[\s-]?|91[\s-]|wa\.me/\+?91|phone=(?:\+|%2b)?91|0)?([6-9](?:[\s-]?\d){9})(?!\d)""")
_TOLL_FREE = re.compile(r"""(?<![\d.])(1[89]00(?:[\s-]?\d){6,7})(?!\d)""")
_UPI = re.compile(r"""(?<![\w.@-])([a-z0-9][\w.-]+@[a-z][a-z0-9]+)(?![\w@-]|\.\w)""")

# Which sites are well known is read from the app itself, so the two cannot drift apart.
_APP = Path(__file__).resolve().parent.parent / "app/src/main"
_KT = (_APP / "java/com/teamtokito/tokito/security/LinkScanner.kt").read_text(encoding="utf-8")
def _hosts(name): return set(re.findall(r'"([^"]+)"', re.search(name + r" = setOf\((.*?)\n    \)", _KT, re.S).group(1)))
_TRUSTED, _SHORT, _CONTENT = _hosts("trustedDomains"), _hosts("shortenerDomains"), _hosts("userContentHosts")
_POPULAR = set((_APP / "assets/security/popular-sites.txt").read_text(encoding="utf-8").split())

def link_kind(link: str) -> str:
    host = re.split(r"[/?#]", link.split("://", 1)[-1])[0].rsplit("@", 1)[-1].split(":")[0].lower().removeprefix("www.")
    parts = host.split("."); parents = {".".join(parts[i:]) for i in range(len(parts) - 1)}
    if host in _CONTENT: return "@anyone"
    if parents & _TRUSTED or host.endswith(".bank.in"): return "@known"
    if parents & _SHORT: return "@anyone"
    return "@known" if parents & _POPULAR or host.endswith((".gov.in", ".nic.in", ".ac.in", ".edu.in")) else "@stranger"

def signs(text: str) -> set:
    """Where the message sends the reader: a well-known site, a page anyone can make, a stranger's site, a mobile, a toll-free number, a UPI ID."""
    plain = re.sub(r"\p{Nd}", lambda m: str(int(m.group())), text).replace("%40", "@")
    links = [m.group().rstrip(".,;!?") for m in _URL.finditer(plain)]
    links = ["https://" + l if l.lower().startswith("www.") else l for l in links] + ["https://" + m.group().rstrip(".,;!?") for m in _BARE.finditer(plain)]
    spoken = lower = plain.lower()
    for l in dict.fromkeys(links):
        if "wa.me" not in l.lower() and "phone=" not in l.lower(): spoken = spoken.replace(l.lower().removeprefix("https://"), " ")
    return {link_kind(l) for l in links} | {m for m, p, t in (("@mobile", _PHONE, spoken), ("@tollfree", _TOLL_FREE, spoken), ("@upi", _UPI, lower)) if p.search(t)}

# The reported scams have their dates blanked and honest messages do not, so a date would seem to prove honesty: dates are left out everywhere.
_GAP = re.compile(r"(?<!\p{L})(?:today|tonight|tomorrow|yesterday|(?:mon|tues|wednes|thurs|fri|satur|sun)day|(?:jan|febr)uary|march|april|june|july|august|(?:sept|nov|dec)ember|october|jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec|am|pm|hours?|hrs?|minutes?|mins?|days?)(?!\p{L})|\x01")

def msg_tokens(text: str, known_signs=None):
    # Digits become 0, so the model learns "a phone number", never one particular number. The app counts 600 UTF-16 units.
    short = text.lower().encode("utf-16-le")[:1200].decode("utf-16-le", "ignore"); out = []
    for part in _GAP.split(re.sub(r"\p{Nd}", "0", short)):
        words = _WORD.findall(part)
        # Pieces of words, so inflected Hindi and Telugu and misspelt lures still match.
        out += words + [a + " " + b for a, b in zip(words, words[1:])] + ["~" + f[i:i + 4] for f in (f"<{w}>" for w in words) for i in range(len(f) - 3) if len(f) > 4]
    return out + sorted(signs(text) if known_signs is None else known_signs)

def msg_counts(text: str, known_signs=None) -> dict:
    out = {}
    for t in msg_tokens(text, known_signs): i = fnv1a(t.encode("utf-8")) % MSG_BUCKETS; out[i] = out.get(i, 0) + 1
    return out
