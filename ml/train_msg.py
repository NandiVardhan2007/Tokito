"""Trains the message model on real messages only: scams that people reported, and honest messages from real phones. Each message counts
by its words, word pairs, word pieces and where it sends the reader (features.msg_tokens).

  python train_msg.py            check only
  python train_msg.py --write    also update the app's model, metrics.json and phish_golden.json
"""
import collections, json, sys, time
import numpy as np, regex as re
from scipy.sparse import csr_matrix
from scipy.sparse.csgraph import connected_components
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.model_selection import GroupKFold
import features as F, indian_messages, real_messages
from hashed import matrix, pack, predict, scores

ASSETS, GOLDEN = "../app/src/main/assets/models/phish/", "../app/src/test/resources/phish_golden.json"
ALERTS = "../app/src/androidTest/assets/app_alerts.tsv"
# For a stranger's message, and for what a company, an app or a saved contact sends. Of 4,912 Indian scam reports that name the sender, 4,911 came from a phone number.
THRESHOLD, THRESHOLD_KNOWN, SEED = 0.8, 0.97, 42
BLANK = re.compile(r"(?:https?:\s*/*\s*)?<[A-Z_]+>")

def load():
    """[(text, is_scam, source, tokens)], each wording once."""
    rows = [(t, y, {"india": "honest_india" if not y else "report_india"}.get(s, "world"), F.msg_tokens(t)) for t, y, s, _ in real_messages.load()]
    for t, here, short in indian_messages.scams():
        signs = {"@anyone" if short else "@stranger"} if "<URL>" in t else set()
        if "<PHONE_NUMBER>" in t: signs.add("@mobile")
        plain = BLANK.sub("\x01", t)
        rows.append((t, 1, "report_india" if here else "report_world", F.msg_tokens(plain, signs | F.signs(plain.replace("\x01", " ")) - {"@upi"})))
    rows += [(t, 0, "honest_" + who, F.msg_tokens(t)) for t, who in indian_messages.honest()]
    seen, out = set(), []
    for r in rows:
        key = " ".join([w for w in r[3] if w[0] not in "~@" and " " not in w][:10])
        if key and key not in seen: seen.add(key); out.append(r)
    return out

def alike(rows):
    """A group number per message; messages that share most of their words get the same one, so a test never holds a reworded copy of a training message."""
    words = [" ".join(w for w in r[3] if w[0] not in "~@" and " " not in w and len(w) > 2) for r in rows]
    V = TfidfVectorizer(sublinear_tf=True, token_pattern=r"\S+").fit_transform(words).tocsr(); I, J = [], []
    for i in range(0, V.shape[0], 2000): C = (V[i:i + 2000] @ V.T).tocoo(); m = C.data >= 0.6; I.append(C.row[m] + i); J.append(C.col[m])
    I, J = np.concatenate(I), np.concatenate(J)
    return connected_components(csr_matrix((np.ones(len(I)), (I, J)), shape=(len(rows),) * 2), directed=False)[1]

def count(tokens):
    return dict(collections.Counter(F.fnv1a(t.encode("utf-8")) % F.MSG_BUCKETS for t in tokens))

def fit(X, y, src, group):
    # One scam reported a hundred times counts like five; foreign scams count less, honest Indian messages more.
    w = np.minimum(1, 5 / np.bincount(group)[group]) * np.where(src == "report_world", 0.3, 1) * np.where(np.char.startswith(src, "honest_"), 3, 1)
    return LogisticRegression(alpha=0.1, max_iter=300).fit(X, y, sample_weight=w)

if __name__ == "__main__":
    rows = load(); y = np.array([r[1] for r in rows]); src = np.array([r[2] for r in rows]); group = alike(rows); X = matrix([count(r[3]) for r in rows], F.MSG_BUCKETS)
    print(collections.Counter(zip(src.tolist(), y.tolist())), "kinds of message:", len(set(group)))
    p, own = np.zeros(len(y)), np.zeros(len(y))
    for tr, te in GroupKFold(5, shuffle=True, random_state=SEED).split(p, y, group):
        m = fit(X[tr], y[tr], src[tr], group[tr]); p[te] = m.predict_proba(X[te])[:, 1]; own[tr] += m.predict_proba(X[tr])[:, 1] / 4
    limit = np.where(src == "honest_company", THRESHOLD_KNOWN, THRESHOLD); bad = y == 1; once = 1 / np.bincount(group)[group]
    india = np.isin(src, ["report_india", "honest_india", "honest_company", "honest_person", "honest_unknown"])
    by = {"real_india": scores((p >= limit)[india], bad[india]), "real_world": scores((p >= limit)[~india], bad[~india])}; overall = scores(p >= limit, bad)
    by["real_india"]["recall_each_wording_once"] = float(np.average((p >= limit)[india & bad], weights=once[india & bad]))
    by["real_india"]["recall_on_its_own_training"] = float((own >= limit)[india & bad].mean())
    print(json.dumps(dict(all_real=overall, **by), indent=1)); print({s: f"{100 * (p >= limit)[src == s].mean():.2f}% of {(src == s).sum()} flagged" for s in sorted(set(src))})
    m = fit(X, y, src, group); blob = pack(m.coef_[0], m.intercept_[0])
    alerts = [l.rstrip("\n").split("\t") for l in open(ALERTS, encoding="utf-8")]  # never trained on
    q = predict(blob, matrix([F.msg_counts(t) for _, t in alerts], F.MSG_BUCKETS)); scam = np.array([k == "scam" for k, _ in alerts])
    print("hand-written alerts:", {t: f"{int((q[~scam] >= t).sum())} of {(~scam).sum()} honest flagged, {int((q[scam] >= t).sum())} of {scam.sum()} scams caught" for t in (THRESHOLD, THRESHOLD_KNOWN)})
    print([f"{q[i]:.2f} {alerts[i][1]}" for i in np.flatnonzero(~scam & (q >= THRESHOLD_KNOWN))])
    if "--write" in sys.argv:
        assert (q[~scam] >= THRESHOLD_KNOWN).mean() <= 0.01 and by["real_india"]["false_positive_rate"] <= 0.02, "too many honest messages are flagged; nothing was written"
        open(ASSETS + "msg.bin", "wb").write(blob)
        metrics = json.load(open(ASSETS + "metrics.json", encoding="utf-8"))
        metrics["message"] = dict(overall, by_source=by, threshold=THRESHOLD, threshold_known=THRESHOLD_KNOWN, train_size=len(y), positives=int(y.sum()), negatives=int(len(y) - y.sum()),
                                  model_kb=round(len(blob) / 1024, 1), trained=time.strftime("%Y-%m-%d"),
                                  evaluation="5-fold cross-validation on real messages; messages that share most of their words are held out together; company messages at the higher limit, as in the app")
        metrics["sources"]["message"] = "Real messages only: UCI SMS Spam Collection, Zenodo 25485809 (SMS gateways, ExAIS), India Spam SMS, Fishing for Smishing (IMC 2025, CC BY 4.0), SMS dataset sample 10k (MIT, without its synthetic rows)"
        json.dump(metrics, open(ASSETS + "metrics.json", "w"), indent=2)
        golden = json.load(open(GOLDEN, encoding="utf-8"))
        check = [t for _, t in alerts] + [r[0] for r in rows if r[2] == "world"][::15]  # never the inbox: it is one person's mail
        counts = [F.msg_counts(t) for t in check]
        golden["message"] = [dict(text=t, pieces=sum(i * n for i, n in c.items()), prob=round(float(v), 6)) for t, c, v in zip(check, counts, predict(blob, matrix(counts, F.MSG_BUCKETS)))]
        json.dump(golden, open(GOLDEN, "w", encoding="utf-8"), ensure_ascii=False); print("written")
