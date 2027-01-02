# Training the models

The two scam models run on the phone. `features.py` turns text into numbers and `PhishTokens` in the app does the same; `PhishTokensTest` replays real examples to prove they agree. Results are in `app/src/main/assets/models/phish/metrics.json`.

## Links (`url.tflite`), on a free Google Colab GPU

```sh
python fetch_links.py            # public phishing lists and real page addresses, about 330 MB
python link_data.py              # writes data/links.tsv.gz
# In Colab (Runtime > T4 GPU), upload data/links.tsv.gz, features.py and train_url.py, then:  !python train_url.py
python use_url_model.py <folder> # with the url.tflite and result.json it made
```

It reads an address letter by letter next to hashed pieces of it. Variants are compared on validation sites; the winner is measured once on sites it never saw. `python popular_sites.py` rebuilds the list of well-known sites the model does not judge, and `scripts/build-threat-hosts.js` the offline phishing list.

## Messages (`msg.tflite`), on any computer

```sh
python train_msg_torch.py --write   # needs torch, scikit-learn, pandas, flatbuffers, regex
```

It refuses to write a model that flags any ordinary alert in `app/src/androidTest/assets/app_alerts.tsv`, which is never trained on.

`real_messages.py` lists and downloads the real SMS sets with their licences; `indian_samples.py` holds the messages our team wrote. `python campaign_link_study.py scores.json` measures how many spam SMS share a number or site.

## Reading tasks out of messages (the language model), on a free Google Colab GPU

```sh
cd llm && python make_train.py   # train.jsonl and the real-message test set
# In Colab (T4 GPU), upload the files of llm/ and the two it wrote, then:  !python train_llm.py  and  !sh convert.sh
```

`eval_set.py` (written by us) and `eval_real.py` (real messages) are the tests; no training message is close to them. `test_model_file.py` scores a `.litertlm` file, which is what counts: packing it into 4 bits costs accuracy. Converting needs more memory than a free Colab has: the workflow "Convert the language model" does it on GitHub, and publishes the result.
