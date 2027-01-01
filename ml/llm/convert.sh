#!/bin/sh
# Waits for train_llm.py, packs ./merged into the 4-bit file the phone runs, then tests that very file. In Colab, after:
#   uv venv conv && uv pip install --python conv/bin/python --prerelease=allow litert-torch-nightly litert-lm-api==0.21.0
# The flags are those of the published Qwen3.5-0.8B_mixed48_h1024.litertlm, so the app and LiteRT-LM 0.21 treat both files alike.
set -e
until grep -q "^DONE" train.log; do sleep 3; done
conv/bin/litert-torch export_hf --model=./merged --output_dir=./out --quantization_recipe='"qwen3_5_mixed48_h1024,dynamic_wi8_afp32"' \
  --apply_gpu_composites=True --fuse_qkv=True --bundle_litert_lm=True --prefill_lengths='[128,1024]' --cache_length=32768
mv out/*.litertlm tokito.litertlm
ls -l tokito.litertlm; sha256sum tokito.litertlm
conv/bin/python test_model_file.py tokito.litertlm
echo CONVERTED
