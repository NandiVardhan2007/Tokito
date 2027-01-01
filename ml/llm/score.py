"""Scores a model on both test sets exactly as the app uses it: the same prompt, the same JSON reading."""
import collections, json, re
from pathlib import Path
from eval_set import ROWS, TOOLS

ROWS = ROWS + [tuple(r) for r in json.loads(Path(__file__).with_name("eval_real.json").read_text(encoding="utf8"))]  # written by make_train.py

PROMPT = '''You are a strict data extraction assistant. Your task is to extract commitments, deadlines, or meetings from the user's message.
You must output ONLY valid JSON and nothing else. No markdown, no explanations.
If the message does NOT contain any task, commitment, meeting, or deadline, you MUST set "what" to "".

Schema:
{ "what": "...", "when": "...", "who": "...", "category": "Work|Personal|Academic", "urgency": "High|Medium|Low", "confidence": 0.0-1.0 }

Example 1:
Message: "Submit the hackathon deck by 10am tomorrow"
Output: { "what": "Submit hackathon deck", "when": "tomorrow 10am", "who": "me", "category": "Academic", "urgency": "High", "confidence": 0.95 }

Example 2 (Code-mixed):
Message: "repu class unda? 9 ki?"
Output: { "what": "class", "when": "tomorrow 9:00", "who": "unknown", "category": "Academic", "urgency": "Medium", "confidence": 0.8 }

Example 3 (Not a task):
Message: "hi how are you"
Output: { "what": "", "when": "", "who": "", "category": "Personal", "urgency": "Low", "confidence": 0.0 }

Message: "%s"
Output:'''

def chat(text):
    """The turn the app sends, with thinking switched off the way the model's own template does it."""
    return "<|im_start|>user\n" + PROMPT % text.replace('"', "'") + "<|im_end|>\n<|im_start|>assistant\n<think>\n\n</think>\n\n"

def parse(reply):
    m = re.search(r"\{.*?\}", reply, re.S)
    try: d = json.loads(m.group(0)) if m else None
    except ValueError: d = None
    if not isinstance(d, dict): return None
    return {k: "" if str(d.get(k) or "").strip().lower() == "null" else str(d.get(k) or "").strip() for k in ("what", "when", "category")}

def score(replies, show=True):
    n = collections.defaultdict(collections.Counter)
    assert len(replies) == len(ROWS)
    for (lang, text, what, when, category), reply in zip(ROWS, replies):
        d = parse(reply); task = bool(what); found = bool(d and d["what"]); right = not task and d is not None and not found
        if task and found:
            w, t = d["what"].lower(), (d["when"] + " " + d["what"]).lower()
            right = any(k in w for k in what) and all(any(k in t for k in group) for group in when)
        for key in ("all", lang):
            c = n[key]; c["n"] += 1; c["right"] += right; c["json"] += d is not None; c["tasks"] += task; c["caught"] += task and found; c["quiet"] += not task; c["false"] += not task and found
            if task and found: c["category"] += d["category"].lower() == category.lower()
        if show and not right: print("  MISS", lang, "|", text, "|", reply.strip().replace("\n", " ")[:170])
    for key, c in n.items():
        print(f"{key:9s} fully right {100*c['right']/c['n']:3.0f}% | tasks noticed {c['caught']}/{c['tasks']} | false tasks {c['false']}/{c['quiet']} | valid JSON {c['json']}/{c['n']} | category right {c['category']}/{c['caught']}")
    return n["all"]["right"] / n["all"]["n"]

def tool_prompt(query):
    return "<|im_start|>user\n" + """Pick a tool for the request. Reply with one line of JSON only.
Tools: person_lookup {"name"}, read_mail {"filter","unread"}, calendar, reminders, none.
Request: what's on my calendar this week
{"tool":"calendar"}
Request: what reminders do I have
{"tool":"reminders"}
Request: who is Ravi Kumar
{"tool":"person_lookup","name":"Ravi Kumar"}
Request: any new mail from Amazon
{"tool":"read_mail","filter":"Amazon","unread":true}
Request: tell me a joke
{"tool":"none"}
Request: %s
""" % query + "<|im_end|>\n<|im_start|>assistant\n<think>\n\n</think>\n\n"

def score_tools(replies):
    wrong = [(q, r.strip()[:90]) for (q, tool), r in zip(TOOLS, replies) if not re.search(r'"tool"\s*:\s*"%s"' % tool, r)]
    print(f"tools picked right {len(TOOLS) - len(wrong)}/{len(TOOLS)}", *wrong, sep="\n  ")
