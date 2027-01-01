"""Tokenizers shared (byte for byte) with the Android app: app/src/main/java/.../ml/PhishModel.kt.
Both turn text into hashed n-gram ids so the TFLite model needs no vocabulary file."""
import re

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
