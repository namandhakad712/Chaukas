import time, sys, torch
from transformers import AutoModel, AutoTokenizer

BASE = "/home/z/my-project/frugal-decision-shield/data/raw/models/qwen3-0.6b-base"
tok = AutoTokenizer.from_pretrained(BASE)
m = AutoModel.from_pretrained(BASE, dtype=torch.bfloat16)
m.eval()
print("params:", sum(p.numel() for p in m.parameters())/1e6, "M")
# representative SMS batch: 8 msgs x ~48 tokens
ids = tok(["Warning! Your KYC is expired. Update now at http://bit.ly/xyz or account blocked today."] * 8,
          return_tensors="pt", padding=True, truncation=True, max_length=64)
with torch.no_grad():
    for _ in range(2):
        out = m(input_ids=ids["input_ids"], attention_mask=ids["attention_mask"])
    t0 = time.time(); n = 5
    for _ in range(n):
        out = m(input_ids=ids["input_ids"], attention_mask=ids["attention_mask"])
    dt = (time.time() - t0) / n
print(f"forward b8xs64: {dt*1000:.0f} ms  -> {8*64/dt:.0f} tok/s fwd")
# rough train step estimate: fwd+bwd+recompute ~ 4x fwd
print(f"est. train step (b8): ~{dt*4:.1f}s ; 300 steps ~ {dt*4*300/60:.0f} min")
