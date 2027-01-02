# Metrics

What was measured, on what, and what was not. Raw values and commands are in [evidence/](evidence/). A figure without a source here is not a claim we make.

## On a real phone

motorola edge 50 pro, Snapdragon 7 Gen 3 (SM7550), Android 16, official 1.5.0 APK from GitHub, 1 January 2027. [Raw values](evidence/b1-phone-1.5.0.txt).

| What | Result | How |
|---|---|---|
| Cold start to the first frame | **171 ms** median (156 to 270, n = 5) | `am start -W` after `am force-stop` |
| Warm start | **55 ms** median (47 to 57, n = 5) | `am start -W` after HOME |
| Smooth scrolling | **96.7%** of 700 frames on time, 95th percentile 17 ms | `dumpsys gfxinfo`, home screen |
| Memory, without the AI loaded | **142 MB** in use, 144 MB later in the background | `dumpsys meminfo`, total PSS |
| APK | **68.7 MB** | File size |

Measured earlier on the same phone, app 1.3.8 debug build, December 2026:

| What | Result | How |
|---|---|---|
| Scam wording to alert | **272 ms** median (228 to 288, n = 10) | [Log](evidence/a1-scam-alert-latency.txt) |
| Judging one message | **0.30 ms** median | [In-app speed test](evidence/a4-speed-test.txt). The message model has been replaced since; same design and size. |
| Judging one link | 0.26 ms median | Same test, with the **previous** link model. The current one is ten times larger and has not been timed on a phone. |

## The language model

The phone-format files themselves, run on a computer, on 172 messages kept out of training. 97 were written by us, 75 are real messages from public sets, nearly all English.

| | Original Qwen3.5-0.8B | Trained by us, 487 MB | Plus: Gemma 4 E2B, 2.5 GB |
|---|---|---|---|
| **Fully right** | 66% | **91%** | 81% |
| On the 75 real messages | 69% | 89% | 69% |
| Tasks noticed | 43 of 81 | 74 of 81 | 81 of 81 |
| ... Hindi | 2 of 9 | 9 of 9 | 9 of 9 |
| ... Telugu | 0 of 9 | 9 of 9 | 9 of 9 |
| ... Hindi or Telugu in English letters | 6 of 18 | 17 of 18 | 18 of 18 |
| Tasks invented | 12 of 91 | 2 of 91 | 24 of 91 |
| Right tool picked | 13 of 18 | 18 of 18 | 18 of 18 |

Plus misses nothing but makes tasks out of ordinary messages, so ours reads messages even where Plus is installed, and Plus does the chatting. We did not measure chat quality; Plus is preferred there because it is the far larger model.

"Fully right" means the task, its time, and nothing invented. Repeat it with `ml/llm/test_model_file.py`. The groups are small: a difference of one or two messages is noise.

## Scam protection

| What | Result | Test |
|---|---|---|
| Phishing links warned about, whole check | 96.7% | 2,351 links, offline list two weeks old |
| ... of those not on that list | 86.3% | |
| Safe pages warned about by mistake | 1.7% of crawled pages, 0.5% of home pages | 12,000 pages |
| Scam messages caught | 89.2%, with 0.2% false alarms | 12,374 real messages |
| ... real Indian messages only | 46.7%, with 0.3% false alarms | 1,909 messages, only 15 of them scams |
| Ordinary app alerts called a scam (likes, songs, updates, offers) | 0 of 146; the model before: 33 | Written by us, never trained on. It caught 25 of 30 scams there; before: 23 |
| Everyday messages that wake the language model | 17.0% | 8,730 real messages |

## Voices

Share of letters a speech recognizer (Whisper large-v3-turbo) got wrong, two or three sentences per voice. This measures clarity, not how natural a voice sounds.

| English | Hindi | Telugu, woman | Telugu, man |
|---|---|---|---|
| 0 to 2% | 1% | 11 to 13% | 12% |

## Not measured

- Speed, memory and battery use of the language model on a phone
- Time of the whole link check on a phone with the current model
- Battery use over a day
- Anything on phones other than the one above; an emulator was used for layout and function only
- Results with real users
