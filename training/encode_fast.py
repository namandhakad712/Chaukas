#!/usr/bin/env python3
"""Fast-path encoder: gold(full) + val(1500) + train(6000 stratified subsample).
Checkpoints every 50 batches (800 rows) so an OOM/kill never loses more than ~2 min.
Writes data/processed/emb_{gold_test,val,train}.npz (+ train_rows.jsonl manifest).
"""
import json, os, time, gc
import numpy as np
import torch
from transformers import AutoModel, AutoTokenizer

ROOT = "/home/z/my-project/frugal-decision-shield"
BASE = f"{ROOT}/data/raw/models/qwen3-0.6b-base"
PROC = f"{ROOT}/data/processed"
MAXLEN, BATCH = 256, 16
N_TRAIN, N_VAL = 6000, 1500

@torch.no_grad()
def encode_split(model, tok, rows, split, out_name, manifest=None):
    final = f"{PROC}/emb_{out_name}.npz"
    if os.path.exists(final):
        print(f"[skip] {out_name} done", flush=True); return
    ckpt = f"{PROC}/emb_{out_name}.npz.partial"
    embs = None; start_i = 0
    if os.path.exists(ckpt):
        d = np.load(ckpt, allow_pickle=True)
        if len(d["ids"]) == len(rows):
            embs = d["pooled"]; start_i = int(d["done"][0])
            print(f"[resume] {out_name}: after row {start_i}", flush=True)
    if embs is None:
        embs = np.zeros((len(rows), model.config.hidden_size), dtype=np.float16)
    order = sorted(range(len(rows)), key=lambda i: len(rows[i]["text"]))
    t0 = time.time(); ntok = 0; i = start_i
    while i < len(order):
        idxs = order[i:i + BATCH]
        enc = tok([rows[j]["text"] for j in idxs], return_tensors="pt", padding=True,
                  truncation=True, max_length=MAXLEN)
        ntok += int(enc["attention_mask"].sum())
        h = model(input_ids=enc["input_ids"], attention_mask=enc["attention_mask"]).last_hidden_state
        mask = enc["attention_mask"].unsqueeze(-1).to(h.dtype)
        pooled = (h * mask).sum(1) / mask.sum(1).clamp(min=1)
        embs[np.array(idxs)] = pooled.to(torch.float16).cpu().numpy()
        i += BATCH
        if (i // BATCH) % 50 == 0:
            el = time.time() - t0
            print(f"  {out_name}: {i}/{len(order)} rows {ntok} tok {el:.0f}s ({ntok/max(el,1):.0f} tok/s)", flush=True)
            np.savez(ckpt, ids=np.array([r["id"] for r in rows]),
                     labels=np.array([r["label"] for r in rows]), pooled=embs, done=np.array([i]))
            gc.collect()
    np.savez_compressed(final, ids=np.array([r["id"] for r in rows]),
                        labels=np.array([r["label"] for r in rows]), pooled=embs)
    if os.path.exists(ckpt): os.remove(ckpt)
    if manifest:
        with open(manifest, "w") as f:
            for r in rows: f.write(json.dumps(r, ensure_ascii=False) + "\n")
    print(f"[done] {out_name}: {len(rows)} rows {time.time()-t0:.0f}s", flush=True)

def subsample(rows, n, seed=11):
    import random
    rnd = random.Random(seed)
    by_key = {}
    for r in rows: by_key.setdefault((r["label"], r["category"]), []).append(r)
    out = []
    total = len(rows)
    for k, pool in by_key.items():
        rnd.shuffle(pool)
        out += pool[:max(1, int(n * len(pool) / total))]
    rnd.shuffle(out)
    return out[:n]

def main():
    torch.set_num_threads(2)
    tok = AutoTokenizer.from_pretrained(BASE)
    if tok.pad_token is None: tok.pad_token = tok.eos_token
    model = AutoModel.from_pretrained(BASE, dtype=torch.bfloat16); model.eval()
    gold = [json.loads(l) for l in open(f"{PROC}/gold_test.jsonl")]
    val = subsample([json.loads(l) for l in open(f"{PROC}/val.jsonl")], N_VAL)
    train = subsample([json.loads(l) for l in open(f"{PROC}/train.jsonl")], N_TRAIN)
    print(f"plan: gold={len(gold)} val={len(val)} train={len(train)}", flush=True)
    encode_split(model, tok, gold, "gold_test", "gold_test")
    encode_split(model, tok, val, "val", "val", manifest=f"{PROC}/val_rows.jsonl")
    encode_split(model, tok, train, "train", "train", manifest=f"{PROC}/train_rows.jsonl")
    print("ALL_ENCODED", flush=True)

if __name__ == "__main__":
    main()
