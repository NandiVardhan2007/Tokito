# Training the models

The two scam models run on the phone. Results are in `app/src/main/assets/models/phish/metrics.json`.

## Links (`url.bin`), on any computer

```sh
python fetch_links.py            # public phishing lists and real page addresses, about 330 MB
python fetch_pages.py            # honest pages on free hosting, Indian sites and short links, about 2 minutes
python link_data.py              # writes data/links.tsv.gz
python train_url.py --write      # needs scikit-learn 1.10, pandas, regex; under a minute
```

It is measured on sites it never saw, then trained on all of them for the app. `python popular_sites.py` rebuilds the list of well-known sites the model does not judge, and `scripts/build-threat-hosts.js` the offline phishing list.

## Messages (`msg.bin`), on any computer

```sh
python train_msg.py --write      # half a minute
```

Real messages only. `real_messages.py` and `indian_messages.py` list and download the sets with their licences; one of them is a real person's inbox, so never commit or print it. Messages that share most of their words are trained on or tested on together, never split.
It refuses to write a model that flags more than 2% of honest Indian messages, or more than 1% of the ordinary alerts in `app/src/androidTest/assets/app_alerts.tsv` at the limit for known senders. Never train on that file. A wrong warning someone shares from the app is already a line of it.
`python campaign_link_study.py scores.json` measures how many spam SMS share a number or site. Both models are one weight per hashed piece of text (`hashed.py`, `features.py`); `HashedModel` and `PhishTokens` in the app do the same, and `PhishTokensTest` replays real examples to prove they agree.

## Reading tasks out of messages (the language model), on a free Google Colab GPU

```sh
cd llm && python make_train.py   # train.jsonl and the real-message test set
# In Colab (T4 GPU), upload the files of llm/ and the two it wrote, then:  !python train_llm.py  and  !sh convert.sh
```

`eval_set.py` (written by us) and `eval_real.py` (real messages) are the tests; no training message is close to them. `test_model_file.py` scores a `.litertlm` file, which is what counts: packing it into 4 bits costs accuracy. Converting needs more memory than a free Colab has: the workflow "Convert the language model" does it on GitHub, and publishes the result.
