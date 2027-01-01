"""Runs the test set on a .litertlm file, the very file the phone runs: python test_model_file.py model.litertlm"""
import os, sys, time
from concurrent.futures import ProcessPoolExecutor
import score

GEMMA = os.environ.get("CHAT") == "gemma"
WORKERS = 1 if GEMMA else 3  # Gemma alone fills the memory

def marks(prompt):
    """The prompts are written with Qwen's chat marks; Gemma 4 has its own, the same ones the app uses (the runtime adds the start mark)."""
    if not GEMMA: return prompt
    text = prompt.split("<|im_start|>user\n", 1)[1].split("<|im_end|>", 1)[0]
    return f"<|turn>user\n{text}<turn|>\n<|turn>model\n"

def run(path, prompts):
    import litert_lm as lm
    lm.set_min_log_severity(lm.LogSeverity.FATAL)
    out = []
    with lm.Engine(path, backend=lm.Backend.CPU(), max_num_tokens=3072) as engine:
        for prompt in prompts:
            with engine.create_session(apply_prompt_template=False, max_output_tokens=160, sampler_config=lm.SamplerConfig(top_k=1, top_p=1.0, temperature=0.05, seed=1)) as s:
                s.run_prefill([marks(prompt)]); out.append(s.run_decode().texts[0])
    return out

def run_all(path, prompts):
    with ProcessPoolExecutor(WORKERS) as pool:
        parts = [pool.submit(run, path, prompts[i::WORKERS]) for i in range(WORKERS)]
        out = [None] * len(prompts)
        for i, p in enumerate(parts): out[i::WORKERS] = p.result()
    return out

if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf8"); t = time.time()
    n = len(score.ROWS); replies = run_all(sys.argv[1], [score.chat(r[1]) for r in score.ROWS] + [score.tool_prompt(q) for q, _ in score.TOOLS])
    print(f"{time.time() - t:.0f}s"); score.score(replies[:n]); score.score_tools(replies[n:])
