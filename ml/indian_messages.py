"""Real Indian messages for train_msg.py. Nothing here is written by us or by a language model.
 - Fishing for Smishing, IMC 2025 (CC BY 4.0), https://github.com/reportsmishing/Smishing-Dataset-IMC25: scam texts that people reported, with names, links and dates blanked
 - SMS dataset sample 10k (MIT), https://huggingface.co/datasets/gandharvbakshi/SMS-dataset-sample-10k: one person's inbox; its rows marked "synthetic" are left out.
   It holds a real person's messages: never commit or print them."""
import re, urllib.request
import pandas as pd
from real_messages import DATA

FILES = {"reports.csv": "https://raw.githubusercontent.com/reportsmishing/Smishing-Dataset-IMC25/main/dataset/final_dataset_output.csv",
         "inbox.csv": "https://huggingface.co/datasets/gandharvbakshi/SMS-dataset-sample-10k/resolve/main/sample_10k.csv"}
COMPANY = r"[A-Za-z]{2}-?[A-Za-z0-9]{3,9}(?:-[A-Z])?|\d{3,8}"  # a registered sender such as VM-SWIGGY, or a short code
INDIAN = r"\bRs\b\.?|\bINR\b|₹|\bSBI\b|Aadhaa?r|\bPAN\b|YONO|HDFC|ICICI|electricity"

def _read(name):
    if not (DATA / name).exists(): (DATA / name).write_bytes(urllib.request.urlopen(FILES[name], timeout=90).read())
    return pd.read_csv(DATA / name, low_memory=False)

def scams():
    """[(text, is_indian, used_a_short_link)] in the app's languages. Adverts and "wrong number" chats are left out: nothing in them says scam."""
    d = _read("reports.csv"); d = d[d.text.notna() & d.language.isin(["English", "Hindi", "Telugu"]) & ~d.scam_type.isin(["spam", "wrong number"])]
    d = d[d.text.str.len().between(25, 700)]
    here = d.original_network_country.eq("IND") | d.language.isin(["Hindi", "Telugu"]) | d.text.str.contains(INDIAN, case=False, regex=True)
    return list(zip(d.text, here, d.url_shortener.notna()))

def honest():
    """[(text, sender)], sender "company", "person" or "unknown". The set's own phishing labels are no use (real Dunzo and Jio messages carry them), so the sender decides."""
    d = _read("inbox.csv"); d = d[d.classification_status.ne("synthetic") & d.sms_text.notna()]; who = d.sender.fillna("").astype(str)
    company = who.str.fullmatch(COMPANY); person = who.str.fullmatch(r"\+?\d{10,13}")
    plain = ~d.is_phishing_original.astype(bool) & ~d.sms_text.str.contains("[\u0900-\u0dff]") & ~d.sms_text.str.fullmatch(r"[a-z0-9 ]+")  # no sender: only rows that look like a real SMS
    keep = (company | plain) & d.sms_text.str.len().ge(12)
    return [(t, "company" if c else "person" if p else "unknown") for t, c, p in zip(d.sms_text[keep], company[keep], person[keep])]
