"""Puts a trained link model into the app: python use_url_model.py <folder with url.tflite and result.json>"""
import json, shutil, sys
from train_msg_torch import ASSETS, GOLDEN

folder = sys.argv[1]
result = json.load(open(f"{folder}/result.json", encoding="utf-8"))
shutil.copy(f"{folder}/url.tflite", ASSETS + "url.tflite")
metrics, golden = (json.load(open(p, encoding="utf-8")) for p in (ASSETS + "metrics.json", GOLDEN))
metrics["url"], golden["url"] = result["metrics"], result["golden"]
metrics["sources"].update(url_positive="Phishing.Database ACTIVE links", url_negative="Common Crawl pages, and home pages of Tranco top sites")
json.dump(metrics, open(ASSETS + "metrics.json", "w", newline="\n"), indent=2)
json.dump(golden, open(GOLDEN, "w", encoding="utf-8", newline="\n"), ensure_ascii=False)
