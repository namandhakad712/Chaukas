#!/usr/bin/env python3
"""Phase 4a: export the decision model (frozen Qwen3 backbone + trained heads) to ONNX.

Graph (static shapes, batch=1, seq<=256, opset 17):
  inputs : input_ids int64 [1, L]  (L fixed per variant), attention_mask int64 [1, L]
  body   : Qwen3Model fp32 (pooled fp32 mean over mask)
  heads  : trained DecisionHead trunk + 3 heads
  outputs: scam_prob fp32 [1]  |  cat_logits fp32 [1,6]  |  risk_score fp32 [1]

The exported fp32 ONNX is the SOURCE for INT4/INT8 quantization (Phase 4b) and the
reference graph for drift verification (Phase 4c).
"""
import argparse, json, os, sys
import numpy as np
import torch

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "training"))
BASE = os.path.join(ROOT, "data/raw/models/qwen3-0.6b-base")
RUNS = os.path.join(ROOT, "training/runs")
ART = os.path.join(ROOT, "artifacts")


class DecisionOnnxWrapper(torch.nn.Module):
    """Full inference graph: backbone pooling + heads. Mean-pool over mask (matches
    training-time pooling: masked mean over final hidden states)."""

    def __init__(self, backbone, head):
        super().__init__()
        self.backbone = backbone
        self.head = head

    def forward(self, input_ids, attention_mask):
        h = self.backbone(input_ids=input_ids, attention_mask=attention_mask).last_hidden_state  # [1,L,1024]
        mask = attention_mask.unsqueeze(-1).to(h.dtype)          # [1,L,1]
        pooled = (h * mask).sum(1) / mask.sum(1).clamp(min=1.0)  # [1,1024]
        out = self.head(pooled)
        scam_prob = torch.sigmoid(out["scam_logit"])             # [1]
        risk = torch.sigmoid(out["risk_raw"]) * 100.0            # [1]
        return scam_prob, out["cat_logits"], risk


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--seq-len", type=int, default=256)
    ap.add_argument("--opset", type=int, default=17)
    args = ap.parse_args()

    from transformers import AutoModel, AutoTokenizer
    from train_decision_head import DecisionHead

    ck = torch.load(os.path.join(RUNS, "head.pt"), weights_only=True)
    head = DecisionHead(**ck["config"])
    head.load_state_dict(ck["state_dict"])
    head.eval()

    backbone = AutoModel.from_pretrained(BASE, dtype=torch.float32)
    backbone.eval()
    wrapper = DecisionOnnxWrapper(backbone, head)
    wrapper.eval()

    L = args.seq_len
    ids = torch.ones((1, L), dtype=torch.int64)
    mask = torch.ones((1, L), dtype=torch.int64)
    os.makedirs(ART, exist_ok=True)
    out_path = os.path.join(ART, "decision_model_fp32.onnx")
    torch.onnx.export(
        wrapper, (ids, mask), out_path,
        input_names=["input_ids", "attention_mask"],
        output_names=["scam_prob", "cat_logits", "risk_score"],
        dynamic_axes=None,          # static shapes for edge predictability
        opset_version=args.opset,
        do_constant_folding=True,
        export_params=True,
    )
    size_mb = os.path.getsize(out_path) / 1e6
    print(f"exported {out_path} ({size_mb:.1f} MB)")

    # ---- sanity: ORT inference equals torch ----
    import onnxruntime as ort
    from transformers import AutoTokenizer
    tok = AutoTokenizer.from_pretrained(BASE)
    if tok.pad_token is None: tok.pad_token = tok.eos_token
    sess = ort.InferenceSession(out_path, providers=["CPUExecutionProvider"])
    text = "SBIINB: Rs.4,500 debited from a/c XX1234. OTP 483920 for login. Do not share OTP."
    enc = tok(text, return_tensors="pt", padding="max_length", truncation=True, max_length=L)
    feeds = {"input_ids": enc["input_ids"].numpy().astype(np.int64),
             "attention_mask": enc["attention_mask"].numpy().astype(np.int64)}
    with torch.no_grad():
        tp, tc, tr = wrapper(enc["input_ids"], enc["attention_mask"])
    op, oc, orr = sess.run(None, feeds)
    print("torch :", float(tp[0]), tp.shape, float(tr[0]))
    print("onnx  :", float(op[0]), oc.shape, float(orr[0]))
    max_abs = max(abs(float(tp[0]) - float(op[0])), float(np.abs(tc.numpy() - oc).max()), abs(float(tr[0]) - float(orr[0])))
    print(f"max |torch-onnx| diff = {max_abs:.6f}")

    # save graph metadata for the drift gate
    meta = {"seq_len": L, "opset": args.opset, "size_mb": round(size_mb, 2),
            "inputs": ["input_ids:int64[1,%d]" % L, "attention_mask:int64[1,%d]" % L],
            "outputs": ["scam_prob:fp32[1]", "cat_logits:fp32[1,6]", "risk_score:fp32[1]"],
            "torch_onnx_max_abs_diff": max_abs,
            "tokenizer": "qwen3 fast tokenizer (tokenizer.json), direct-loading on Android"}
    with open(os.path.join(ART, "onnx_export_meta.json"), "w") as f:
        json.dump(meta, f, indent=2)
    print("saved artifacts/onnx_export_meta.json")

if __name__ == "__main__":
    main()
