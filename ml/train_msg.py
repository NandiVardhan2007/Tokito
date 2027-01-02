"""Trains the message model: which words, word pairs, word pieces and kinds of link or number (features.msg_tokens) speak for a scam.
A linear model on purpose: on messages by authors it had not seen it beat the small neural network used before, which learnt wordings by heart.

  python train_msg.py            check only
  python train_msg.py --write    also update the app's model, metrics.json and phish_golden.json
"""
import json, struct, sys, time
import numpy as np
from scipy.sparse import csr_matrix
from sklearn.linear_model import LogisticRegression
from sklearn.model_selection import GroupKFold
import features as F, indian_samples, other_samples, real_messages

ASSETS, GOLDEN = "../app/src/main/assets/models/phish/", "../app/src/test/resources/phish_golden.json"
ALERTS = "../app/src/androidTest/assets/app_alerts.tsv"
THRESHOLD, THRESHOLD_APP, SEED = 0.75, 0.9, 42  # a person's message, and what an app says by itself

def matrix(texts):
    start, at, value = [0], [], []
    for t in texts:
        c = F.msg_counts(t); v = 1 + np.log(np.array(list(c.values()), dtype=float))
        at += c.keys(); value += list(v / np.sqrt((v ** 2).sum())); start.append(len(at))
    return csr_matrix((value, at, start), shape=(len(texts), F.MSG_BUCKETS), dtype=np.float32)

def fit(X, y): return LogisticRegression(alpha=0.1, max_iter=300).fit(X, y)

def load():
    rows = [(t, y, "real_india" if s == "india" else "real_world", g) for t, y, s, g in real_messages.load()]
    rows += [(t, y, "written_india", f"#{g}") for t, y, g in indian_samples.generate()] + other_samples.load()
    ids = {}
    return [r[0] for r in rows], np.array([r[1] for r in rows]), np.array([ids.setdefault(r[3], len(ids)) for r in rows]), np.array([r[2] for r in rows])

def scores(p, y, w=None):
    w = np.ones(len(y)) if w is None else w; hit, bad = p >= THRESHOLD, y == 1
    tp, fn, fp, tn = (float(w[a].sum()) for a in (hit & bad, ~hit & bad, hit & ~bad, ~hit & ~bad))
    pr, rc = tp / max(tp + fp, 1e-9), tp / (tp + fn)
    return dict(accuracy=(tp + tn) / (tp + tn + fp + fn), precision=pr, recall=rc, f1=2 * pr * rc / max(pr + rc, 1e-9),
                false_positive_rate=fp / (fp + tn), test_size=round(float(w.sum())), scams=round(float(w[bad].sum())))

def cross_validate(X, y, groups, src):
    p = np.zeros(len(y))
    for tr, te in GroupKFold(5, shuffle=True, random_state=SEED).split(p, y, groups): p[te] = fit(X[tr], y[tr]).predict_proba(X[te])[:, 1]
    w = np.where(src == "written_india", 1 / np.bincount(groups)[groups], 1.0)  # a written type counts once, a real message counts as itself
    real = np.isin(src, ["real_world", "real_india"]); by = {s: scores(p[src == s], y[src == s], w[src == s]) for s in ("real_world", "real_india", "written_india")}
    new = src == "audited"  # an author the model has never read
    by["unseen_author"] = scores(fit(X[~new], y[~new]).predict_proba(X[new])[:, 1], y[new])
    return scores(p[real], y[real]), by

def pack(m):
    """What the app reads: bias and scale as floats, then one signed byte per bucket."""
    w = m.coef_[0]; scale = float(np.abs(w).max() / 127)
    return struct.pack("<ff", float(m.intercept_[0]), scale) + np.round(w / scale).astype(np.int8).tobytes()

def predict(blob, X):
    bias, scale = struct.unpack_from("<ff", blob); w = np.frombuffer(blob, np.int8, offset=8).astype(np.float64)
    return 1 / (1 + np.exp(-(bias + scale * (X @ w))))

if __name__ == "__main__":
    texts, y, groups, src = load(); X = matrix(texts)
    overall, by = cross_validate(X, y, groups, src)
    print(json.dumps(dict(all_real=overall, **by), indent=1))
    blob = pack(fit(X, y))
    alerts = [l.rstrip("\n").split("\t") for l in open(ALERTS, encoding="utf-8")]  # never trained on
    p = predict(blob, matrix([t for _, t in alerts])); scam = np.array([k == "scam" for k, _ in alerts])
    shown = lambda rows: [f"{p[i]:.2f} {alerts[i][1]}" for i in np.flatnonzero(rows)]
    print(json.dumps(dict(alerts=len(alerts), false_alarms=shown(~scam & (p >= THRESHOLD)), missed=shown(scam & (p < THRESHOLD))), ensure_ascii=False, indent=1))
    if "--write" in sys.argv:
        ok = p[~scam]
        assert (ok >= THRESHOLD_APP).sum() == 0 and (ok >= THRESHOLD).mean() <= 0.01, "too many ordinary alerts are flagged; nothing was written"
        open(ASSETS + "msg.bin", "wb").write(blob)
        metrics = json.load(open(ASSETS + "metrics.json", encoding="utf-8"))
        metrics["message"] = dict(overall, by_source=by, accuracy_by_source={s: v["accuracy"] for s, v in by.items()}, threshold=THRESHOLD, threshold_app=THRESHOLD_APP,
                                  train_size=len(y), positives=int(y.sum()), negatives=int(len(y) - y.sum()), model_kb=round(len(blob) / 1024, 1), trained=time.strftime("%Y-%m-%d"),
                                  evaluation="5-fold cross-validation, similar wordings held out together, near-copies removed; headline figures are on real messages only; unseen_author: a set whose author was left out of training")
        metrics["sources"]["message"] = "Real: UCI SMS Spam Collection, Zenodo 25485809 (SMS gateways, ExAIS), India Spam SMS. Written: by our team (English, Hinglish, Hindi, Telugu, app alerts), Indian Scam SMS synthetic audited (Ridham115, CC BY 4.0), Indian Multilingual Scam & Ham SMS (anmolshrivastav, MIT)"
        json.dump(metrics, open(ASSETS + "metrics.json", "w"), indent=2)
        golden = json.load(open(GOLDEN, encoding="utf-8")); golden.pop("judged", None)
        check = [t for _, t in alerts] + texts[::60]
        golden["message"] = [dict(text=t, pieces=sum(i * n for i, n in F.msg_counts(t).items()), prob=round(float(q), 6)) for t, q in zip(check, predict(blob, matrix(check)))]
        json.dump(golden, open(GOLDEN, "w", encoding="utf-8"), ensure_ascii=False)
        print("written")
