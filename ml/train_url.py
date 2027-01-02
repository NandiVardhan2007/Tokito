"""Trains the link model from data/links.tsv.gz, which link_data.py writes; about a minute on any computer. Each address counts by its hashed
pieces (features.url_tokens). Measured once on sites it never saw, then trained on everything for the app.

  python train_url.py            check only
  python train_url.py --write    also update the app's model, metrics.json and phish_golden.json
"""
import gzip, json, sys, time
from multiprocessing import Pool
import numpy as np
from scipy.sparse import vstack
from sklearn.linear_model import SGDClassifier
import features as F
from hashed import matrix, pack, predict, scores

ASSETS, GOLDEN, SEED = "../app/src/main/assets/models/phish/", "../app/src/test/resources/phish_golden.json", 42
FALSE_ALARMS = 0.005  # the share of honest pages on validation sites that may be doubted

def pieces(urls): return matrix([F.url_counts(u) for u in urls], F.URL_BUCKETS)

def fit(X, y, src):
    w = np.where(src == "sms", 10.0, 1.0)  # few, and the very links people get
    return SGDClassifier(loss="log_loss", alpha=3e-7, max_iter=8, tol=None, random_state=SEED, average=True).fit(X, y, sample_weight=w)

if __name__ == "__main__":
    rows = [l.rstrip("\n").split("\t") for l in gzip.open("data/links.tsv.gz", "rt", encoding="utf-8")]; urls = [r[0] for r in rows]
    y, src, fold = np.array([r[1] == "1" for r in rows]), np.array([r[2] for r in rows]), np.array([float(r[3]) for r in rows])
    with Pool(4) as pool: X = vstack(pool.map(pieces, [urls[i:i + 30000] for i in range(0, len(urls), 30000)])).tocsr()
    # So few SMS links exist that half of their sites are needed for the test.
    sms = src == "sms"; tr, va, te = np.where(sms, fold < .5, fold < .8), (fold >= .8) & (fold < .9) & ~sms, np.where(sms, fold >= .5, fold >= .9)
    m = fit(X[tr], y[tr], src[tr]); blob = pack(m.coef_[0], m.intercept_[0]); p = predict(blob, X)
    limit = float(np.ceil(np.quantile(p[va & np.isin(src, ["crawl", "page-india", "page-free"])], 1 - FALSE_ALARMS) * 1000) / 1000)
    from fetch_pages import FREE
    free = np.array([any(f".{h}/" in u + "/" for h in FREE) for u in urls]); hit = p >= limit; share = lambda rows: float(hit[rows].mean())
    by = {"new_phishing": share(te & (src == "phishing-new")), "free_hosted_phishing": share(te & free & y), "pages": share(te & (src == "crawl")), "home_pages": share(te & (src == "home")),
          "indian_pages": share(te & (src == "page-india")), "free_hosted_pages": share(te & (src == "page-free")), "short_links": share(te & (src == "page-short")), "links_in_sms": share(te & sms)}
    own = {"new_phishing": share(tr & (src == "phishing-new")), "pages": share(tr & (src == "crawl"))}
    test = te & (src != "phishing-old") & ~sms; overall = scores(hit[test], y[test])
    print(json.dumps(dict(limit=limit, flagged_on_unseen_sites=by, flagged_in_its_own_training=own, overall=overall), indent=1))
    if "--write" in sys.argv:
        m = fit(X, y, src); blob = pack(m.coef_[0], m.intercept_[0]); open(ASSETS + "url.bin", "wb").write(blob)
        metrics = json.load(open(ASSETS + "metrics.json", encoding="utf-8"))
        metrics["url"] = dict(overall, threshold=limit, flagged=by, train_size=len(y), positives=int(y.sum()), negatives=int((~y).sum()), model_kb=round(len(blob) / 1024, 1), trained=time.strftime("%Y-%m-%d"))
        metrics["sources"].update(url_positive="Phishing.Database links", url_negative="Common Crawl pages (also on free hosting, in India and behind short links), home pages of Tranco top sites, links in honest Indian SMS")
        json.dump(metrics, open(ASSETS + "metrics.json", "w"), indent=2)
        golden = json.load(open(GOLDEN, encoding="utf-8")); pick = np.random.default_rng(SEED).choice(np.flatnonzero(~sms), 300, replace=False)
        golden["url"] = [dict(text=urls[i], pieces=sum(F.url_counts(urls[i])), prob=round(float(q), 6)) for i, q in zip(pick, predict(blob, X[pick]))]
        json.dump(golden, open(GOLDEN, "w", encoding="utf-8"), ensure_ascii=False); print("written")
