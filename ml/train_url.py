"""Trains the link model on a GPU from links.tsv.gz, which link_data.py writes. Made for Google Colab: upload links.tsv.gz,
features.py and this file, choose a T4 GPU, run `!python train_url.py`, and give the two results to use_url_model.py.

It reads an address letter by letter (convolutions) next to the hashed pieces of features.py. Variants are compared on
the validation sites only; the chosen one is then measured once on the test sites and written as url.tflite + result.json.
"""
import gzip, json, os, time
import numpy as np, tensorflow as tf
import features as F

L = tf.keras.layers; TARGET_FPR, t0 = 0.01, time.time()
print("GPU:", tf.config.list_physical_devices("GPU"), flush=True); tf.keras.utils.set_random_seed(42)
rows = [l.rstrip("\n").split("\t") for l in gzip.open("links.tsv.gz", "rt", encoding="utf-8")]
texts = [r[0] for r in rows]; y = np.array([r[1] == "1" for r in rows], np.float32); src = np.array([r[2] for r in rows]); fold = np.array([float(r[3]) for r in rows])
memo = {}
def pieces(u):
    out = np.zeros(F.URL_LEN, np.int32)
    for k, g in enumerate(F.url_tokens(u)[:F.URL_LEN]):
        i = memo.get(g)
        if i is None: i = memo[g] = F.fnv1a(g.encode("utf-8")) % F.URL_BUCKETS + 1
        out[k] = i
    return out
P = np.stack([pieces(u) for u in texts]); C = np.array([F.url_chars(u) for u in texts], np.int32)
tr, va, te = np.flatnonzero(fold < .8), np.flatnonzero((fold >= .8) & (fold < .9)), np.flatnonzero((fold >= .9) & (src != "phishing-old"))
print(len(tr), len(va), len(te), "prepared %.0fs" % (time.time() - t0), flush=True)

def masked_mean(x): e, ids = x; m = tf.cast(ids > 0, tf.float32)[..., None]; return tf.reduce_sum(e * m, 1) / tf.maximum(tf.reduce_sum(m, 1), 1.)
def build(width, pieces_dim, drop):
    chars, ids = tf.keras.Input((F.CHAR_LEN,), dtype="int32", name="chars"), tf.keras.Input((F.URL_LEN,), dtype="int32", name="pieces")
    x = L.Embedding(F.CHARS, 32)(chars); x = L.SpatialDropout1D(0.1)(x)
    x = L.Concatenate()([L.Conv1D(width, k, padding="same", activation="relu")(x) for k in (2, 3, 5, 7)]); x = L.BatchNormalization()(x); x = L.MaxPooling1D(2)(x)
    for w in (width * 2, width * 2):
        h = L.BatchNormalization()(L.Conv1D(w, 3, padding="same", activation="relu")(x)); x = L.MaxPooling1D(2)(L.Concatenate()([x, h]))
    parts = [L.GlobalMaxPooling1D()(x), L.GlobalAveragePooling1D()(x)]
    if pieces_dim: parts.append(L.Lambda(masked_mean)([L.Embedding(F.URL_BUCKETS + 1, pieces_dim)(ids), ids]))
    h = L.Dropout(drop)(L.Concatenate()(parts)); h = L.Dropout(drop)(L.Dense(128, activation="relu")(h))
    return tf.keras.Model([chars, ids], L.Dense(1, activation="sigmoid")(h))
def feed(idx, train):
    d = tf.data.Dataset.from_tensor_slices(idx.astype(np.int64)); d = d.shuffle(len(idx), seed=42) if train else d
    get = lambda i: tf.numpy_function(lambda j: (C[j], P[j], y[j]), [i], (tf.int32, tf.int32, tf.float32))
    def shape(c, p, t): c.set_shape((None, F.CHAR_LEN)); p.set_shape((None, F.URL_LEN)); t.set_shape((None,)); return (c, p), t
    return d.batch(1024).map(get, tf.data.AUTOTUNE).map(shape).prefetch(8)
def caught(p, idx, q): real = p[src[idx] == "crawl"]; return float((p[src[idx] == "phishing-new"] >= np.quantile(real, 1 - q)).mean())
best = None
for name, width, dim, drop, epochs in (("letters", 64, 0, .3, 6), ("letters+pieces", 64, 32, .3, 5), ("letters+pieces wide", 128, 32, .4, 7)):
    m = build(width, dim, drop); steps = epochs * (len(tr) // 1024 + 1)
    m.compile(tf.keras.optimizers.AdamW(tf.keras.optimizers.schedules.CosineDecay(2e-3, steps), weight_decay=1e-3), tf.keras.losses.BinaryCrossentropy(label_smoothing=0.02))
    m.fit(feed(tr, True), epochs=epochs, verbose=2); p = m.predict(feed(va, False), verbose=0).ravel(); s = caught(p, va, TARGET_FPR)
    print("VALIDATION", name, *("%.1f%%@%.1f%%" % (100 * caught(p, va, q), 100 * q) for q in (.02, .01, .005)), "params", m.count_params(), "%.0fs" % (time.time() - t0), flush=True)
    if best is None or s > best[0]: best = (s, name, m, p)
_, name, m, p = best; threshold = float(np.ceil(np.quantile(p[src[va] == "crawl"], 1 - TARGET_FPR) * 1000) / 1000)
q = m.predict(feed(te, False), verbose=0).ravel(); hit, bad = q >= threshold, y[te] == 1
tp, fn, fp, tn = (int(a.sum()) for a in (hit & bad, ~hit & bad, hit & ~bad, ~hit & ~bad))
r = dict(accuracy=(tp + tn) / len(te), precision=tp / (tp + fp), recall=tp / (tp + fn), f1=2 * tp / (2 * tp + fp + fn), false_positive_rate=fp / (fp + tn), threshold=threshold,
         test_size=len(te), train_size=len(tr), positives=int(y.sum()), negatives=int((1 - y).sum()), accuracy_by_source={s: float((hit == bad)[src[te] == s].mean()) for s in ("phishing-new", "crawl", "home")}, trained=time.strftime("%Y-%m-%d"))
conv = tf.lite.TFLiteConverter.from_keras_model(m); conv.optimizations = [tf.lite.Optimize.DEFAULT]; conv.target_spec.supported_types = [tf.float16]
open("url.tflite", "wb").write(conv.convert()); it = tf.lite.Interpreter("url.tflite"); it.allocate_tensors(); print([(d["name"], d["shape"].tolist()) for d in it.get_input_details()])
pick = np.random.default_rng(42).choice(te, 12, replace=False); gold = []
for i in pick:
    for d in it.get_input_details(): it.set_tensor(d["index"], (C if d["shape"][1] == F.CHAR_LEN else P)[i:i + 1])
    t1 = time.perf_counter(); it.invoke(); ms = (time.perf_counter() - t1) * 1000; gold.append(dict(text=texts[i], chars=C[i].tolist(), ids=P[i].tolist(), prob=float(it.get_tensor(it.get_output_details()[0]["index"])[0][0])))
r["model_kb"] = round(os.path.getsize("url.tflite") / 1024, 1); print("CHOSEN", name, json.dumps(r, indent=1), "last call %.2f ms" % ms, "%.0fs" % (time.time() - t0))
json.dump(dict(metrics=r, golden=gold), open("result.json", "w"))
