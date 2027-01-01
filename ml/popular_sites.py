"""Writes app/src/main/assets/security/popular-sites.txt: Tranco's 10,000 most popular sites, minus every site the phishing list has a link on.
The link model does not judge these sites; the rules and the phishing list still do. Run fetch_links.py first."""
import csv, io, zipfile
from link_data import host, site

top = [row[1] for row in csv.reader(io.TextIOWrapper(zipfile.ZipFile("data/tranco.zip").open("top-1m.csv")))][:10000]
bad = {site(host(u.strip())) for u in open("data/phishing-links-ACTIVE.txt", encoding="utf-8", errors="ignore") if u.startswith("http")}
keep = sorted(d for d in top if d not in bad and site(d) == d)
open("../app/src/main/assets/security/popular-sites.txt", "w", encoding="utf-8", newline="\n").write("\n".join(keep) + "\n")
print(len(keep), "sites")
