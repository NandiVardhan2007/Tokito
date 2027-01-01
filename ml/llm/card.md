---
license: apache-2.0
base_model: Qwen/Qwen3.5-0.8B
language: [en, hi, te]
library_name: litert-lm
pipeline_tag: text-generation
tags: [litert-lm, on-device, android, information-extraction]
---

# Tokito Qwen3.5-0.8B

[Qwen3.5-0.8B](https://huggingface.co/Qwen/Qwen3.5-0.8B) (Apache-2.0), fine-tuned to find the task, time and category in a short message in English, Hindi, Telugu, and Hindi or Telugu typed in English letters. It runs inside [Tokito](https://github.com/NandiVardhan2007/Tokito), an Android assistant, without internet. **Changed from the original:** the weights (LoRA, merged) and the format (4-bit and 8-bit LiteRT-LM, the recipe of `litert-community/Qwen3.5-0.8B`, `mixed48_h1024`). Needs LiteRT-LM 0.20 or later.

## Results

The `.litertlm` files themselves, on 172 messages kept out of training. "Fully right" means the task, its time, and nothing invented.

| | Original, same 4-bit format | This model |
|---|---|---|
| **Fully right, all 172** | 66% | **91%** |
| English (35) | 86% | 94% |
| Hindi typed in English letters (17) | 71% | 94% |
| Hindi (16) | 44% | 100% |
| Telugu typed in English letters (13) | 38% | 77% |
| Telugu (16) | 44% | 88% |
| Real messages (75) | 69% | 89% |
| Tasks noticed | 43 of 81 | 74 of 81 |
| Tasks invented where there was none | 12 of 91 | 2 of 91 |
| Right tool picked for a question | 13 of 18 | 18 of 18 |

97 of the messages were written by the same team that wrote most of the training data; the 75 real ones, nearly all English, come from public SMS sets and are the fairer measure. The sets are small: read differences of a few messages as noise.

## Training

One pass over 8,558 examples on a free Colab T4: messages put together from phrases, about 900 real everyday messages with no task in them, 61 real ones labelled by hand, 450 tool-picking questions, and 600 of the original model's own answers so that it keeps its other skills. Real messages: UCI SMS Spam Collection (CC BY 4.0), a Zenodo smishing set (CC BY 4.0), India Spam SMS (MIT). Questions: databricks-dolly-15k (CC BY-SA 3.0). Code: `ml/llm` in the Tokito repository.

## Limits

It can miss a task or read a time wrongly, so the app shows its findings for the person to check. General answers are those of a very small model. Not for medical, legal or financial decisions.
