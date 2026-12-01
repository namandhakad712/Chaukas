#!/usr/bin/env python3
"""Phase 3a: encode train/val/gold corpora through frozen Qwen3-0.6B-Base (bf16, CPU).

Caches masked-mean-pooled 1024-d final hidden states per row -> data/processed/emb_{split}.npz
(id, pooled fp16). This is the frugal-CPU substitute for full-corpus backprop: the head is
trained on cached embeddings in seconds; LoRA escalation (if the gate fails) recomputes the
top layers only.

Pooling definition (must match ONNX export exactly):
  pooled = sum(hidden * mask) / clamp(sum(mask), min=1)   over the seq axis, final norm output.
"""
import json, os, time
import numpy as np
import torch
from transformers import AutoModel, AutoTokenizer

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
BASE = os.path.join(ROOT, "data/raw/models/qwen3-0.6b-base")
PROC = os.path.join(ROOT, "data/processed")
MAXLEN = 256
BATCH = 32

@torch.no_grad()
def main():
    torch.set_num_threads(2)
    tok = AutoTokenizer.from_pretrained(BASE)
    if tok.pad_token is None:
        tok.pad_token = tok.eos_token
    model = AutoModel.from_pretrained(BASE, dtype=torch.bfloat16)
    model.eval()
    print("backbone params (M):", sum(p.numel() for p in model.parameters()) / 1e6, flush=True)

    for split in ["train", "val", "gold_test"]:
        rows = [json.loads(l) for l in open(os.path.join(PROC, f"{split}.jsonl"))]
        final = os.path.join(PROC, f"emb_{split}.npz")
        ckpt = os.path.join(PROC, f"emb_{split}.npz.partial")
        if os.path.exists(final):
            print(f"[skip] {split} already encoded"); continue
        embs = None; start_i = 0
        if os.path.exists(ckpt):
            d = np.load(ckpt, allow_pickle=True)
            if len(d["ids"]) == len(rows):
                embs = d["pooled"]; start_i = int(d["done"][0])
                print(f"[resume] {split}: continuing after row {start_i}", flush=True)
        if embs is None:
            embs = np.zeros((len(rows), model.config.hidden_size), dtype=np.float16)
        # sort by length for dense batching, remember original order
        order = sorted(range(len(rows)), key=lambda i: len(rows[i]["text"]))
        t0 = time.time(); ntok = 0
        i = start_i
        while i < len(order):
            idxs = order[i:i + BATCH]
            texts = [rows[j]["text"] for j in idxs]
            enc = tok(texts, return_tensors="pt", padding=True, truncation=True, max_length=MAXLEN)
            ntok += int(enc["attention_mask"].sum())
            out = model(input_ids=enc["input_ids"], attention_mask=enc["attention_mask"])
            h = out.last_hidden_state          # [B, L, H] bf16
            mask = enc["attention_mask"].unsqueeze(-1).to(h.dtype)
            pooled = (h * mask).sum(1) / mask.sum(1).clamp(min=1)
            embs[np.array(idxs)] = pooled.to(torch.float16).cpu().numpy()
            i += BATCH
            if (i // BATCH) % 100 == 0:
                el = time.time() - t0
                print(f"  {split}: {i}/{len(order)} rows, {ntok} tok, {el:.0f}s ({ntok/max(el,1):.0f} tok/s)", flush=True)
            if (i // BATCH) % 500 == 0:  # checkpoint every ~16k rows
                np.savez(ckpt, ids=np.array([r["id"] for r in rows]),
                         labels=np.array([r["label"] for r in rows]),
                         pooled=embs, done=np.array([i]))
        np.savez_compressed(final,
                            ids=np.array([r["id"] for r in rows]),
                            labels=np.array([r["label"] for r in rows]),
                            pooled=embs)
        if os.path.exists(ckpt): os.remove(ckpt)
        print(f"[done] {split}: {len(rows)} rows in {time.time()-t0:.0f}s -> emb_{split}.npz", flush=True)

if __name__ == "__main__":
    main()
