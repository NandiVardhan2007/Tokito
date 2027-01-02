"""Real, honest pages of the kinds fetch_links.py finds too few of: sites on free hosting, Indian sites and short links. From the
Common Crawl URL index (https://commoncrawl.org), read straight from its files. Links only: no page is opened. Writes data/pages.tsv."""
import bisect, json, os, random, urllib.request, zlib
from concurrent.futures import ThreadPoolExecutor

BASE, r = "https://data.commoncrawl.org/cc-index/collections/CC-MAIN-2026-51/indexes/", random.Random(42)
FREE = """vercel.app netlify.app github.io pages.dev web.app firebaseapp.com webflow.io weebly.com wixsite.com blogspot.com herokuapp.com onrender.com glitch.me r2.dev
workers.dev gitbook.io square.site godaddysites.com framer.app replit.app lovable.app streamlit.app wordpress.com notion.site surge.sh appspot.com azurewebsites.net
mystrikingly.com duckdns.org 000webhostapp.com teachable.com repl.co amplifyapp.com framer.website carrd.co my.canva.site blogspot.in sites.google.com""".split()
SHORT = "bit.ly tinyurl.com cutt.ly rb.gy is.gd t.ly tiny.cc rebrand.ly shorturl.at s.id goo.gl forms.gle amzn.to lnkd.in t.me wa.me linktr.ee onelink.me app.link page.link".split()

def get(name, span=None):
    q = urllib.request.Request(BASE + name, headers={"User-Agent": "link-model-training/1.0", **({"Range": f"bytes={span[0]}-{span[0] + span[1] - 1}"} if span else {})})
    return urllib.request.urlopen(q, timeout=60).read()

def links(block, statuses):
    _, name, at, size, *_ = block.split("\t")
    try: text = zlib.decompressobj(31).decompress(get(name, (int(at), int(size)))).decode("utf-8", "ignore")
    except Exception: return []
    out = []
    for line in text.splitlines():
        try: row = json.loads(line[line.index("{"):])
        except ValueError: continue
        if row.get("status") in statuses: out.append(row["url"])
    return out

if __name__ == "__main__":
    if not os.path.exists("data/cluster.idx"): open("data/cluster.idx", "wb").write(get("cluster.idx"))
    index = open("data/cluster.idx", encoding="utf-8").read().splitlines()
    def blocks(key, most):  # the index is sorted by reversed host name; the block before the first match also holds some
        a, b = bisect.bisect_left(index, key), bisect.bisect_right(index, key + "~"); found = index[max(0, a - 1):b]
        return r.sample(found, min(most, len(found)))
    jobs = [("free", h, b) for h in FREE for b in blocks(",".join(reversed(h.split("."))) + ("," if h != "sites.google.com" else ")"), 8)]
    jobs += [("short", h, b) for h in SHORT for b in blocks(",".join(reversed(h.split("."))), 4)] + [("india", "in", b) for b in blocks("in,", 160)]
    with ThreadPoolExecutor(12) as pool: found = list(pool.map(lambda j: links(j[2], ("200", "301", "302") if j[0] == "short" else ("200",)), jobs))
    rows = sorted({(k, u) for (k, h, _), us in zip(jobs, found) for u in us if len(u) < 400 and "\t" not in u and (u.split("//", 1)[-1].split("/")[0].split(":")[0].removeprefix("www.") + ".").endswith(h + ".")})
    open("data/pages.tsv", "w", encoding="utf-8").write("\n".join(f"{k}\t{u}" for k, u in rows)); print({k: sum(x[0] == k for x in rows) for k in ("free", "short", "india")}, "from", len(jobs), "blocks,", sum(not f for f in found), "empty")
