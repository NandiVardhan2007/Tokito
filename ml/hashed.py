"""The kind of model both scam checks use: one weight per hashed piece of the text. The app's HashedModel reads the same file."""
import struct
import numpy as np
from scipy.sparse import csr_matrix

def matrix(counts, buckets):
    start, at, value = [0], [], []
    for c in counts:
        v = 1 + np.log(np.array(list(c.values()) or [1.0])); at += list(c) or [0]; value += list(v / np.sqrt((v ** 2).sum())); start.append(len(at))
    return csr_matrix((np.array(value, np.float32), np.array(at, np.int32), np.array(start)), shape=(len(counts), buckets))

def pack(weights, bias):
    """Bias and scale as floats, then one signed byte per piece."""
    scale = float(np.abs(weights).max() / 127)
    return struct.pack("<ff", float(bias), scale) + np.round(weights / scale).astype(np.int8).tobytes()

def predict(blob, X):
    bias, scale = struct.unpack_from("<ff", blob); w = np.frombuffer(blob, np.int8, offset=8).astype(np.float64)
    return 1 / (1 + np.exp(-(bias + scale * (X @ w))))

def scores(hit, bad):
    tp, fn, fp, tn = (int(a.sum()) for a in (hit & bad, ~hit & bad, hit & ~bad, ~hit & ~bad)); pr, rc = tp / max(tp + fp, 1), tp / max(tp + fn, 1)
    return dict(accuracy=(tp + tn) / max(len(bad), 1), precision=pr, recall=rc, f1=2 * pr * rc / max(pr + rc, 1e-9), false_positive_rate=fp / max(fp + tn, 1), test_size=len(bad), scams=int(bad.sum()))
