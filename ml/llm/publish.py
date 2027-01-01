"""Uploads tokito.litertlm and its model card (card.md) to Hugging Face. Run in a Colab cell with:  %run publish.py
The token comes from Colab's Secrets (HF_TOKEN, a write token); it is never printed or saved. Prints what Downloads.kt needs."""
import hashlib, os
from google.colab import userdata
from huggingface_hub import CommitOperationAdd, HfApi

REPO, FILE = "nandivardhandev/tokito-qwen3.5-0.8b", "tokito.litertlm"
api = HfApi(token=userdata.get("HF_TOKEN"))
assert api.whoami()["name"] == REPO.split("/")[0], "this token belongs to another account"
sha, size = hashlib.file_digest(open(FILE, "rb"), "sha256").hexdigest(), os.path.getsize(FILE)
api.create_repo(REPO, exist_ok=True)
commit = api.create_commit(REPO, [CommitOperationAdd(FILE, FILE), CommitOperationAdd("README.md", "card.md")], commit_message="Tokito model")
lfs = api.get_paths_info(REPO, FILE, revision=commit.oid)[0].lfs
assert lfs.sha256 == sha and lfs.size == size, "the uploaded file differs"
print(commit.oid, size, sha)
