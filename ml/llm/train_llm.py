"""Teaches Qwen3.5-0.8B to read messages for Tokito, on a GPU (made for a free Colab T4):
pip install -U transformers peft datasets flash-linear-attention; python train_llm.py [again]
Scores the model before and after on the test sets, then writes the merged model to ./merged. "again" skips the score before."""
import json, random, sys, time, torch
import torch.nn.functional as F
from peft import LoraConfig, get_peft_model
from transformers import AutoModelForCausalLM, AutoTokenizer
from score import ROWS, TOOLS, chat, score, score_tools, tool_prompt

BASE, EPOCHS, BATCH, MICRO, LR = "Qwen/Qwen3.5-0.8B", 1, 16, 8, 2e-4
random.seed(1); torch.manual_seed(1)
tok = AutoTokenizer.from_pretrained(BASE); tok.padding_side = "left"
END = "<|im_end|>\n"; PAD = tok.pad_token_id if tok.pad_token_id is not None else tok.convert_tokens_to_ids("<|im_end|>")
model = AutoModelForCausalLM.from_pretrained(BASE, dtype=torch.float16, device_map="cuda").eval()

def generate(prompts, limit, size=24):
    """Replies in the order of the prompts; each ends at the end of the turn."""
    order, out = sorted(range(len(prompts)), key=lambda i: len(prompts[i])), [None] * len(prompts)
    for k in range(0, len(order), size):
        ids = order[k:k + size]; x = tok([prompts[i] for i in ids], return_tensors="pt", padding=True, add_special_tokens=False).to("cuda")
        with torch.no_grad(), torch.autocast("cuda", torch.float16): y = model.generate(**x, max_new_tokens=limit, do_sample=False, pad_token_id=PAD, eos_token_id=tok.convert_tokens_to_ids("<|im_end|>"))
        for i, row in zip(ids, y[:, x["input_ids"].shape[1]:]): out[i] = tok.decode(row, skip_special_tokens=False).replace("<|endoftext|>", "")
    return out

def test(name):
    t = time.time(); replies = [r.split("<|im_end|>")[0] for r in generate([chat(r[1]) for r in ROWS], 120)]
    print(f"== {name} ({time.time() - t:.0f}s)", flush=True); score_tools(generate([tool_prompt(q) for q, _ in TOOLS], 40)); return score(replies, show=name != "before")

def turn(text): return f"<|im_start|>user\n{text}<|im_end|>\n<|im_start|>assistant\n<think>\n\n</think>\n\n"

def own_answers():
    """The model's own answers to other requests. Learning them back keeps it from forgetting how to chat, summarise and pick tools."""
    from datasets import load_dataset
    asks = [r["instruction"] for r in load_dataset("databricks/databricks-dolly-15k", split="train") if not r["context"] and len(r["instruction"]) < 160]
    random.shuffle(asks); prompts = [turn(a) for a in asks[:600]]
    t = time.time(); replies = generate(prompts, 96, 48); print(f"own answers {time.time() - t:.0f}s", flush=True)
    return [(p, r) for p, r in zip(prompts, replies)]  # an answer cut short simply has no end mark

before = 0. if "again" in sys.argv else test("before")
pairs = [(chat(r["message"]) if "message" in r else tool_prompt(r["ask"]), r["reply"] + END) for r in map(json.loads, open("train.jsonl", encoding="utf8"))] + own_answers()
data = []
for p, r in pairs:
    a, b = tok(p, add_special_tokens=False)["input_ids"], tok(r, add_special_tokens=False)["input_ids"]
    data.append((a + b, [-100] * len(a) + b))
print(len(data), "examples, longest", max(len(a) for a, _ in data), "tokens", flush=True)

torch.cuda.empty_cache()
model = get_peft_model(model, LoraConfig(r=16, lora_alpha=32, lora_dropout=.05, target_modules="all-linear", exclude_modules=["lm_head"], task_type="CAUSAL_LM"))
for p in model.parameters():
    if p.requires_grad: p.data = p.data.float()
inner = model.get_base_model(); model.print_trainable_parameters(); model.config.use_cache = False; model.train()
params = [p for p in model.parameters() if p.requires_grad]; opt = torch.optim.AdamW(params, lr=LR, weight_decay=.01); scaler = torch.amp.GradScaler("cuda")
batches = []
for _ in range(EPOCHS):  # alike lengths together, in random order
    random.shuffle(data); part = [b for k in range(0, len(data), BATCH * 20) for c in [sorted(data[k:k + BATCH * 20], key=lambda d: len(d[0]))] for b in (c[j:j + BATCH] for j in range(0, len(c), BATCH))]; random.shuffle(part); batches += part
sched = torch.optim.lr_scheduler.OneCycleLR(opt, LR, total_steps=len(batches) + 1, pct_start=.05, anneal_strategy="cos")
t, run = time.time(), 0.
for step, batch in enumerate(batches, 1):
    loss = 0.; answers = sum(x != -100 for _, b in batch for x in b)
    for part in (batch[k:k + MICRO] for k in range(0, len(batch), MICRO)):
        n = max(len(a) for a, _ in part); ids = torch.full((len(part), n), PAD); lab = torch.full((len(part), n), -100); mask = torch.zeros(len(part), n, dtype=torch.long)
        for i, (a, b) in enumerate(part): ids[i, :len(a)] = torch.tensor(a); lab[i, :len(b)] = torch.tensor(b); mask[i, :len(a)] = 1
        lab = lab[:, 1:].cuda(); said = lab != -100
        with torch.autocast("cuda", torch.float16):
            hidden = inner.model(input_ids=ids.cuda(), attention_mask=mask.cuda()).last_hidden_state[:, :-1]
            out = inner.lm_head(hidden[said])  # scores over 248,000 words, so for the answers only: the prompts would fill the GPU
        part_loss = F.cross_entropy(out.float(), lab[said], reduction="sum") / answers
        scaler.scale(part_loss).backward(); loss += part_loss.item()
    scaler.unscale_(opt); torch.nn.utils.clip_grad_norm_(params, 1.); scaler.step(opt); scaler.update(); opt.zero_grad(set_to_none=True); sched.step()
    run = loss if step == 1 else .95 * run + .05 * loss
    if step in (1, 5, 20) or step % 50 == 0: print(f"step {step}/{len(batches)} loss {run:.4f} {(time.time() - t) / step:.2f}s a step", flush=True)
model.eval(); model.config.use_cache = True
after = test("after"); print(f"fully right: {before:.1%} -> {after:.1%}")
for q in ("Tell me a short joke.", "What is a UPI scam and how do I stay safe?", "भारत की राजधानी क्या है?"): print("Q", q, "\nA", generate([turn(q)], 90)[0][:300])
model = model.merge_and_unload(); model.save_pretrained("merged"); tok.save_pretrained("merged"); print("DONE", flush=True)
