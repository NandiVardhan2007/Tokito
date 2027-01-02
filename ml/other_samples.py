"""Indian scam and honest messages written by other people with language models, so train_msg.py does not only learn our own wording.
 - Indian Scam SMS, synthetic and audited (CC BY 4.0), https://huggingface.co/datasets/Ridham115/indian-scam-sms-synthetic-audited
 - Indian Multilingual Scam & Ham SMS (MIT), https://huggingface.co/datasets/anmolshrivastav/scam_ham_india_14_languages"""
import urllib.request
import pandas as pd
from real_messages import DATA, template

SETS = {
    "audited": ("https://huggingface.co/datasets/Ridham115/indian-scam-sms-synthetic-audited/resolve/main/data/synthetic_audited.csv", {"en", "hi", "hinglish", "te_en"}),
    "lang14": ("https://huggingface.co/datasets/anmolshrivastav/scam_ham_india_14_languages/resolve/main/scam_ham_india_14_languages.csv", {"English", "Hindi", "Hinglish", "Telugu"}),
}

def load():
    """[(text, is_scam, source, group)] in the languages of the app."""
    rows = []
    for name, (url, languages) in SETS.items():
        file = DATA / f"{name}.csv"
        if not file.exists(): file.write_bytes(urllib.request.urlopen(url, timeout=60).read())
        d = pd.read_csv(file, encoding="utf-8")
        d = d[d.language.isin(languages)].drop_duplicates("text")
        rows += [(t, int(l == "scam"), name, name + " ".join(template(t).split()[:3])) for t, l in zip(d.text, d.label)]
    return rows
