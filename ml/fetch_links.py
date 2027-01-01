"""Downloads the link data for link_data.py into ml/data (about 330 MB, not committed). Links only: no page is opened.
 - Phishing.Database ACTIVE links (MIT), https://github.com/Phishing-Database/Phishing.Database
 - Tranco top sites, https://tranco-list.eu
 - Random pieces of the Common Crawl URL index, https://commoncrawl.org: real pages with their real paths"""
import json, os, random, urllib.request, zlib
from concurrent.futures import ThreadPoolExecutor

CRAWL = "https://data.commoncrawl.org/cc-index/collections/CC-MAIN-2026-51/indexes/cdx-%05d.gz"
CHUNK, r = 300_000, random.Random(42)

def get(url, headers={}):
    return urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "link-model-training/1.0", **headers}), timeout=40)

def piece(shard):
    """URLs from the first whole gzip block(s) after a random point of one index file."""
    try:
        size = int(urllib.request.urlopen(urllib.request.Request(CRAWL % shard, method="HEAD", headers={"User-Agent": "link-model-training/1.0"}), timeout=40).headers["Content-Length"])
        at = r.randrange(max(1, size - CHUNK)); raw = get(CRAWL % shard, {"Range": f"bytes={at}-{at + CHUNK - 1}"}).read()
    except Exception as e:
        return shard, "", [repr(e)[:80]], []
    urls, first, i = [], "", raw.find(b"\x1f\x8b\x08")
    while i >= 0:
        try:
            text = zlib.decompressobj(31).decompress(raw[i:]).decode("utf-8", "ignore").splitlines()
        except zlib.error:
            text = []
        for line in text:
            key, _, rest = line.partition(" "); j = rest.find("{")
            try: row = json.loads(rest[j:])
            except ValueError: continue
            first = first or key
            if isinstance(row, dict) and row.get("status") == "200" and "html" in row.get("mime", ""): urls.append(row["url"])
        i = raw.find(b"\x1f\x8b\x08", i + 3)
    return shard, first, [], urls

if __name__ == "__main__":
    os.makedirs("data", exist_ok=True)
    for name, url in (("phishing-links-ACTIVE.txt", "https://phish.co.za/latest/phishing-links-ACTIVE.txt"), ("tranco.zip", "https://tranco-list.eu/top-1m.csv.zip")):
        if not os.path.exists("data/" + name):
            with open("data/" + name, "wb") as f: f.write(get(url).read())
    with ThreadPoolExecutor(10) as pool:
        found = list(pool.map(piece, [r.randrange(300) for _ in range(900)]))
        # The index is sorted by reversed host name, so Indian (.in) sites sit together; take more of those.
        below = [s for s, k, _, _ in found if k and k < "in,"]; above = [s for s, k, _, _ in found if k and k > "in~"]
        india = range(max(below), min(above) + 1)
        found += list(pool.map(piece, [r.choice(india) for _ in range(150)]))
    urls = sorted({u for *_, us in found for u in us})
    with open("data/crawl-urls.txt", "w", encoding="utf-8") as f: f.write("\n".join(urls))
    print(len(urls), "crawled links;", sum(bool(e) for _, _, e, _ in found), "failed pieces;", [e for _, _, e, _ in found if e][:2], "india shards", list(india))
