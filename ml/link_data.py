"""Builds data/links.tsv.gz, the training rows for train_url.py (run fetch_links.py and fetch_pages.py first).

Phishing: the Phishing.Database lists. Safe: pages from the Common Crawl index, home pages of Tranco sites, and the links in honest Indian SMS.
No address is made up. Each row carries a fold number drawn from its site, so a whole site is either trained on or held out. On free
hosting every name is somebody else's, so there the site is the full host name.
"""
import collections, csv, glob, gzip, io, random, zipfile
from urllib.parse import urlsplit
from fetch_pages import FREE

SEED = 42
SECOND_LEVEL = {"co", "com", "org", "net", "gov", "ac", "edu", "res", "nic", "gen", "ind", "firm", "or", "ne", "go"}

def host(u):
    try: return (urlsplit(u).hostname or "").removeprefix("www.")
    except ValueError: return ""

def site(h):
    p = h.split(".")
    return ".".join(p[-3:] if len(p) > 2 and len(p[-1]) == 2 and p[-2] in SECOND_LEVEL else p[-2:])

def owner(u):
    h = host(u)
    return h if h.endswith(tuple("." + f for f in FREE)) else site(h)

def more_pages(r, bad, seen):
    """Honest free-hosted, Indian and short links from fetch_pages.py, and the links of honest Indian SMS whose site the app does not know."""
    import features as F, indian_messages
    left, per, out = {"free": 90000, "india": 60000, "short": 20000}, collections.Counter(), []
    pages = [l.rstrip("\n").split("\t") for l in open("data/pages.tsv", encoding="utf-8")]; r.shuffle(pages)
    for kind, u in pages:
        h = host(u)
        if not h or h in bad or u in seen or not left[kind] or per[h] >= {"free": 2, "india": 6, "short": 3000}[kind] or (kind == "india" and not u.split(h, 1)[-1].strip("/")): continue
        per[h] += 1; left[kind] -= 1; out.append((u, 0, "page-" + kind))
    honest = [x["Msg"] for x in csv.DictReader(open("data/india-sms.csv", encoding="utf-8")) if x["Msg"]] + [t for t, who in indian_messages.honest() if who == "company"]
    sms = {m.group().rstrip(".,;!?") for t in honest for p in (F._URL, F._BARE) for m in p.finditer(t)}
    sms = sorted({u if u.lower().startswith("http") else "https://" + u for u in sms})
    return out + [(u, 0, "sms") for u in sms if host(u) and host(u) not in bad and F.link_kind(u) == "@stranger"]

def links(path):
    return [u for u in (l.strip() for l in open(path, encoding="utf-8", errors="ignore")) if u.startswith("http") and len(u) < 400 and "." in host(u)]

def tranco():
    return [row[1] for row in csv.reader(io.TextIOWrapper(zipfile.ZipFile("data/tranco.zip").open("top-1m.csv")))]

def load(seed=SEED):
    """[(address, is_phishing, source, site)]; source phishing-new means the site was not on any older list."""
    r = random.Random(seed)
    now = links("data/phishing-links-ACTIVE.txt")
    old = [u for p in sorted(glob.glob("data/phishing-links-20*.txt")) for u in links(p)]
    bad, before = {host(u) for u in now + old}, {site(host(u)) for u in old}
    top = tranco(); popular = set(top[:10000])
    crawl = [u for p in sorted(glob.glob("data/crawl-urls*.txt")) for u in links(p) if host(u) not in bad and site(host(u)) not in bad]
    def cap(urls, per_host, per_site):  # no single site dominates
        hosts, sites, out = collections.Counter(), collections.Counter(), []
        for u in r.sample(urls, len(urls)):
            h = host(u); s = site(h)
            if hosts[h] < per_host and sites[s] < per_site: hosts[h] += 1; sites[s] += 1; out.append(u)
        return out
    rows = [(u, 1, "phishing-old" if site(host(u)) in before else "phishing-new") for u in cap(now, 3, 1500)]
    rows += [(u, 1, "phishing-old") for u in cap(old, 2, 1500)[:260000]]
    crawl = cap(sorted(set(crawl)), 15, 60)
    rows += [(u, 0, "crawl") for u in crawl] + [(f"https://{h}/", 0, "home") for h in sorted({host(u) for u in crawl})]
    rows += [(f"https://{d}/", 0, "home") for d in r.sample(top, 160000) if d not in bad]
    rows = [x for x in rows if not (x[1] and site(host(x[0])) == host(x[0]) and host(x[0]) in popular)]  # a popular site on the list was hacked or listed by mistake
    rows += more_pages(r, bad, {u for u, _, _ in rows})
    out = []
    for u, y, s in rows:  # "www." and a trailing slash are given at random to both classes, so neither is a clue
        scheme, _, rest = u.partition("://"); rest = rest.removeprefix("www.").rstrip("/")
        out.append((f"{scheme}://" + ("www." if r.random() < 0.4 else "") + rest + ("/" if r.random() < 0.5 else ""), y, s, owner(u)))
    return out

if __name__ == "__main__":
    rows = load()
    with gzip.open("data/links.tsv.gz", "wt", encoding="utf-8", newline="\n") as out:
        out.writelines(f"{u}\t{y}\t{s}\t{random.Random(f'{SEED}{g}').random()}\n" for u, y, s, g in rows if "\t" not in u)
    print(collections.Counter(s for _, _, s, _ in rows), "sites", len({g for *_, g in rows}))
