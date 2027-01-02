"""Retrains the message model on the real messages of real_messages.py plus the Indian ones our team wrote (indian_samples.py):
almost no real Indian scams are published. 5-fold check with whole wordings held out; real and written messages are scored apart.
The learned weights replace those inside the existing msg.tflite, whose structure stays the same.

  python train_msg_torch.py            compare only
Scores count a message as caught only if the app would also ask the model about it (features.worth_judging).
  python train_msg_torch.py --write    also update the app's model, metrics.json and phish_golden.json
"""
import json, struct, sys, time
import numpy as np, torch
from flatbuffers.table import Table
from flatbuffers import number_types as N
from sklearn.model_selection import GroupKFold
import features as F, indian_samples, real_messages

ASSETS, GOLDEN = "../app/src/main/assets/models/phish/", "../app/src/test/resources/phish_golden.json"
ALERTS = "../app/src/androidTest/assets/app_alerts.tsv"
THRESHOLD, SEED = 0.7, 42

class Net(torch.nn.Module):
    def __init__(self):
        super().__init__()
        self.emb = torch.nn.Embedding(F.MSG_BUCKETS + 1, 16)
        self.d1, self.d2, self.drop = torch.nn.Linear(16, 16), torch.nn.Linear(16, 1), torch.nn.Dropout(0.3)
        torch.nn.init.uniform_(self.emb.weight, -0.05, 0.05)
        for d in (self.d1, self.d2):
            torch.nn.init.xavier_uniform_(d.weight); torch.nn.init.zeros_(d.bias)
    def forward(self, ids):
        mask = (ids != 0).float()[..., None]
        mean = (self.emb(ids) * mask).sum(1) / mask.sum(1).clamp(min=1)
        return self.d2(torch.relu(self.d1(self.drop(mean)))).squeeze(1)

def fit(X, y, seed):
    torch.manual_seed(seed)
    net = Net(); opt = torch.optim.Adam(net.parameters(), lr=0.003, eps=1e-7); loss = torch.nn.BCEWithLogitsLoss()
    for _ in range(8):
        for b in torch.randperm(len(y)).split(128):
            n = int((X[b] != 0).sum(1).max().clamp(min=1))
            opt.zero_grad(); loss(net(X[b][:, :n]), y[b]).backward(); opt.step()
    return net.eval()

@torch.no_grad()
def predict(net, X): return torch.sigmoid(net(X)).numpy()

def load(samples):
    real = real_messages.load(); written = samples.generate()
    texts = [r[0] for r in real] + [t for t, _, _ in written]
    y = np.array([r[1] for r in real] + [l for _, l, _ in written], dtype=np.float32)
    ids = {}; groups = np.array([ids.setdefault(k, len(ids)) for k in [r[3] for r in real] + [f"#{g}" for _, _, g in written]])
    src = np.array(["real_india" if r[2] == "india" else "real_world" for r in real] + ["written_india"] * len(written))
    return texts, torch.tensor([F.msg_ids(t) for t in texts]), y, groups, src, np.array([F.worth_judging(t) for t in texts])

def cross_validate(X, y, groups, src, judged, seed):
    p = np.zeros(len(y))
    for tr, te in GroupKFold(5, shuffle=True, random_state=seed).split(p, y, groups):
        p[te] = predict(fit(X[tr], torch.tensor(y[tr]), seed), X[te])
    p[~judged] = 0
    w = np.where(src == "written_india", 1 / np.bincount(groups)[groups], 1.0)  # a written type counts once, a real message counts as itself
    def scores(rows):
        hit, bad = p >= THRESHOLD, y == 1
        tp, fn, fp, tn = (float(w[rows & a].sum()) for a in (hit & bad, ~hit & bad, hit & ~bad, ~hit & ~bad))
        pr, rc = tp / (tp + fp), tp / (tp + fn)
        return dict(accuracy=(tp + tn) / (tp + tn + fp + fn), precision=pr, recall=rc, f1=2 * pr * rc / (pr + rc),
                    false_positive_rate=fp / (fp + tn), test_size=round(float(w[rows].sum())), scams=round(float(w[rows & bad].sum())))
    return scores(src != "written_india"), {s: scores(src == s) for s in ("real_world", "real_india", "written_india")}

def write_weights(path, net):
    b = bytearray(open(path, "rb").read()); root = Table(b, struct.unpack_from("<I", b, 0)[0])
    def vec(t, f): o = t.Offset(4 + 2 * f); return (t.Vector(o), t.VectorLen(o)) if o else (0, 0)
    def tables(t, f): a, n = vec(t, f); return [Table(b, t.Indirect(a + 4 * i)) for i in range(n)]
    new = {tuple(w.shape): w for w in (net.emb.weight, net.d1.weight, net.d1.bias, net.d2.weight, net.d2.bias)}
    buffers, done = tables(root, 4), []
    for t in tables(tables(root, 2)[0], 0):
        a, n = vec(t, 0); shape = struct.unpack_from(f"<{n}i", b, a) if n else ()
        o = t.Offset(8); at, size = vec(buffers[t.Get(N.Uint32Flags, o + t.Pos) if o else 0], 0)
        ty = t.Offset(6); is_float = not ty or t.Get(N.Int8Flags, ty + t.Pos) == 0
        if is_float and shape in new and size == 4 * int(np.prod(shape)):
            b[at:at + size] = new[shape].detach().numpy().astype("<f4").tobytes(); done.append(shape)
    assert sorted(done) == sorted(new), done
    open(path, "wb").write(b)

if __name__ == "__main__":
    texts, X, y, groups, src, judged = load(indian_samples)
    overall, by = cross_validate(X, y, groups, src, judged, SEED)
    print(json.dumps(by, indent=1))
    if "--write" in sys.argv:
        net = fit(X, torch.tensor(y), SEED)
        alerts = [l.rstrip("\n").split("\t") for l in open(ALERTS, encoding="utf-8")]  # never trained on
        hit = (predict(net, torch.tensor([F.msg_ids(t) for _, t in alerts])) >= THRESHOLD) & np.array([F.worth_judging(t) for _, t in alerts])
        false, missed = ([t for (k, t), h in zip(alerts, hit) if k == kind and h == wrong] for kind, wrong in (("ok", True), ("scam", False)))
        print(json.dumps(dict(alerts=len(alerts), false_alarms=false, missed=missed), ensure_ascii=False, indent=1))
        assert not false, "an ordinary app alert is flagged; nothing was written"
        write_weights(ASSETS + "msg.tflite", net)
        metrics = json.load(open(ASSETS + "metrics.json", encoding="utf-8")); old = metrics["message"]
        metrics["message"] = dict(old, **overall, by_source=by, accuracy_by_source={s: v["accuracy"] for s, v in by.items()},
                                  train_size=len(y), positives=int(y.sum()), negatives=int(len(y) - y.sum()), trained=time.strftime("%Y-%m-%d"), evaluation="5-fold cross-validation, similar wordings held out together; headline figures are on real messages only; a message the app would not ask the model about counts as not flagged")
        metrics["sources"]["message"] = "Real: UCI SMS Spam Collection, Zenodo 25485809 (SMS gateways, ExAIS), India Spam SMS. Written by our team: Indian scam and normal messages (English, Hinglish, Hindi, Telugu) and app alerts"
        json.dump(metrics, open(ASSETS + "metrics.json", "w"), indent=2)
        golden = json.load(open(GOLDEN, encoding="utf-8")); rows = np.random.default_rng(SEED).choice(len(y), 12, replace=False)
        golden["message"] = [dict(text=texts[i], ids=X[i].tolist(), prob=float(q)) for i, q in zip(rows, predict(net, X[rows]))]
        golden["judged"] = [dict(text=t, judged=F.worth_judging(t)) for t in [t for _, t in alerts] + [texts[i] for i in range(0, len(texts), 60)]]
        json.dump(golden, open(GOLDEN, "w", encoding="utf-8"), ensure_ascii=False)
