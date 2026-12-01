#!/usr/bin/env python3
"""One-off repair: repoint external-data references in the existing reduced graph.

The original reduce_for_quant.py copied tensor bytes into decision_model_reduced.onnx.data
but left each tensor's external_data location pointing at the SOURCE
(decision_model_fp32.onnx.data, old offsets). Bytes in the reduced .data are identical,
appended in initializer iteration order after [embed int8 (155582464 B), embed scale (607744 B)].
This script recomputes those offsets and repoints every external tensor, then validates
via an ORT smoke run (expect scam_prob=0.383737 on ids [5,10,15,20]).
"""
import os, sys
import numpy as np
import onnx
from onnx import external_data_helper as edh
from onnx import TensorProto

ART = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "artifacts")
ONNX_PATH = os.path.join(ART, "decision_model_reduced.onnx")
DATA_NAME = "decision_model_reduced.onnx.data"
EMB = "backbone.embed_tokens.weight"
EMB_W8_NBYTES = 151936 * 1024          # int8 packed
EMB_SCALE_NBYTES = 151936 * 4          # fp32

def ext_info(t):
    d = {e.key: e.value for e in t.external_data}
    return d.get("location"), int(d.get("offset", -1)), int(d.get("length", -1))

def main():
    m = onnx.load(ONNX_PATH, load_external_data=False)
    g = m.graph
    header = EMB_W8_NBYTES + EMB_SCALE_NBYTES
    total_expect = os.path.getsize(ONNX_PATH + ".data")

    cur = header
    repointed, inline = 0, 0
    for t in g.initializer:
        if t.name in (EMB, "embed_tokens.w_int8", "embed_tokens.scale"):
            continue                      # already correct (written by reduce with new refs)
        loc, off, ln = ext_info(t)
        if loc is None:
            inline += 1
            continue
        assert cur + ln <= total_expect, f"offset overrun at {t.name}: {cur}+{ln} > {total_expect}"
        t.raw_data = b""
        edh.set_external_data(t, location=DATA_NAME, offset=cur, length=ln)
        t.data_location = TensorProto.EXTERNAL
        cur += ln
        repointed += 1
    print(f"[repair] repointed {repointed} external tensors (+{inline} inline); end offset {cur} of {total_expect}")
    assert cur == total_expect, "byte accounting mismatch — aborting"

    onnx.checker.check_model(m, full_check=False)
    with open(ONNX_PATH, "wb") as f:
        f.write(m.SerializeToString(deterministic=True))
    print(f"[repair] saved {ONNX_PATH}")

    import onnxruntime as ort
    so = ort.SessionOptions(); so.intra_op_num_threads = 2
    sess = ort.InferenceSession(ONNX_PATH, sess_options=so, providers=["CPUExecutionProvider"])
    ids = np.zeros((1, 128), dtype=np.int64); mask = np.zeros((1, 128), dtype=np.int64)
    ids[0, :4] = [5, 10, 15, 20]; mask[0, :4] = 1
    out = sess.run(None, {"input_ids": ids, "attention_mask": mask})
    p = float(out[0][0])
    print(f"[repair] smoke: scam_prob={p:.6f} (expected 0.383737)")
    assert abs(p - 0.383737) < 5e-3, "smoke mismatch — reduced .data bytes not aligned with offsets"

if __name__ == "__main__":
    main()
