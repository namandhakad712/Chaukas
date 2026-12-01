#!/usr/bin/env python3
"""Phase 4b-0: memory-safe model reduction before INT4/INT8 quantization.

The 4GB-RAM sandbox cannot hold the 2.38GB fp32 model + quantizer working set in one
process (OOM EXIT=137 twice). This script streams the external-data file and produces
decision_model_reduced.onnx (+ .data, ~1.9GB) where:

  - backbone.embed_tokens.weight (fp32 622MB, consumed by ONE Gather node) is converted
    to symmetric per-row int8 + per-row fp32 scales. Runtime pattern (cheap on-device):
      ids_flat = Reshape(input_ids, [-1])
      q        = Gather(w_int8,  ids_flat)          # [L,1024] int8 — only L rows
      s        = Gather(scale,   ids_flat)          # [L] fp32
      deq      = DequantizeLinear(q, s, axis=0)     # [L,1024] fp32
      out      = Reshape(deq, [1,L,1024])           # same name as the old Gather output
    (DequantizeLinear AFTER Gather: never materializes the fp32 table at inference.)
  - every other external tensor is copied byte-for-byte into the new .data file in
    <=16MB chunks (no full-model materialization).

Peak RSS of this script: <~400MB (chunked embed quantization). All other fp32 weights
stay fp32; MatMulNBitsQuantizer / quantize_dynamic then process the reduced graph.
"""
import argparse, os, struct, sys
import numpy as np
import onnx
from onnx import external_data_helper as edh
from onnx import helper, TensorProto

CHUNK_ROWS = 16384
COPY_CHUNK = 16 * 1024 * 1024

def ext_info(t):
    d = {e.key: e.value for e in t.external_data}
    return d.get("location"), int(d.get("offset", 0)), int(d.get("length", 0))

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--src", default="decision_model_fp32.onnx")
    ap.add_argument("--out", default="decision_model_reduced.onnx")
    args = ap.parse_args()

    src_onnx, src_data = args.src, args.src + ".data"
    out_onnx, out_data = args.out, args.out + ".data"
    for p in (out_onnx, out_data):
        if os.path.exists(p):
            os.remove(p)

    print(f"[load] {src_onnx} (external data kept on disk)")
    m = onnx.load(src_onnx, load_external_data=False)
    g = m.graph
    assert len(g.node) > 0

    # ---- locate the embedding Gather + its weight initializer ----
    emb_node = None
    for n in g.node:
        if n.op_type == "Gather" and n.input[0] == "backbone.embed_tokens.weight":
            emb_node = n
            break
    assert emb_node is not None, "embedding Gather not found"
    out_name = emb_node.output[0]
    print(f"[found] node {emb_node.name}: Gather(backbone.embed_tokens.weight, input_ids) -> {out_name}")

    emb = next(t for t in g.initializer if t.name == "backbone.embed_tokens.weight")
    loc, off, ln = ext_info(emb)
    vocab, hidden = emb.dims[0], emb.dims[1]
    print(f"[embed] dims {vocab}x{hidden} fp32, ext offset={off} length={ln}")

    src = np.memmap(src_data, dtype=np.uint8, mode="r")
    w_fp32 = np.memmap(src_data, dtype=np.float32, mode="r", offset=off, shape=(vocab, hidden))

    # ---- pass 1: quantize embedding to per-row symmetric int8, streaming ----
    scale = np.zeros(vocab, dtype=np.float32)
    q_rows = np.empty((vocab, hidden), dtype=np.int8)   # 155MB
    for r0 in range(0, vocab, CHUNK_ROWS):
        r1 = min(vocab, r0 + CHUNK_ROWS)
        blk = np.asarray(w_fp32[r0:r1])                 # <=64MB fp32 chunk
        amax = np.abs(blk).max(axis=1)
        s = np.maximum(amax / 127.0, 1e-8).astype(np.float32)
        scale[r0:r1] = s
        q = np.rint(blk / s[:, None]).clip(-127, 127).astype(np.int8)
        q_rows[r0:r1] = q
        if (r0 // CHUNK_ROWS) % 4 == 0:
            print(f"[embed-q] rows {r0}/{vocab}", flush=True)

    # honest numeric check on 3 random slices
    rng = np.random.default_rng(0)
    for idx in rng.integers(0, vocab, 3):
        orig = np.asarray(w_fp32[idx])
        recon = q_rows[idx].astype(np.float32) * scale[idx]
        rel = float(np.abs(recon - orig).max() / max(1e-9, float(np.abs(orig).max())))
        print(f"[embed-q] row {idx}: max|err|={np.abs(recon-orig).max():.5f} rel={rel:.5f} scale={scale[idx]:.5f}")

    # ---- write the new external data file ----
    W8, SC = "embed_tokens.w_int8", "embed_tokens.scale"
    offsets = {}
    with open(out_data, "wb") as f:
        f.write(q_rows.tobytes())
        offsets[W8] = (0, q_rows.nbytes)
        f.write(scale.tobytes())
        offsets[SC] = (q_rows.nbytes, scale.nbytes)
        for t in g.initializer:
            if t.name == emb.name:
                continue
            loc_t, off_t, ln_t = ext_info(t)
            if loc_t is None:
                continue                      # inline tensor (raw_data in proto)
            cur = f.tell()
            remaining, pos = ln_t, off_t
            while remaining > 0:
                n = min(COPY_CHUNK, remaining)
                f.write(src[pos:pos + n].tobytes())
                pos += n; remaining -= n
            offsets[t.name] = (cur, ln_t)
            # CRITICAL: repoint the tensor to the NEW file/offset (else the saved graph
            # keeps referencing the OLD fp32 .data and breaks when that file is removed)
            t.raw_data = b""
            edh.set_external_data(t, location=out_data, offset=cur, length=ln_t)
            t.data_location = TensorProto.EXTERNAL
        total = f.tell()
    print(f"[data] wrote {out_data} ({total/1e6:.1f} MB)")

    # ---- rebuild the graph ----
    def make_ext_tensor(name, dtype, dims, location, offset, length):
        t = TensorProto()
        t.name = name
        t.data_type = dtype
        t.dims.extend(dims)
        t.raw_data = b""          # onnx>=1.23: raw_data must exist before external-data setup
        edh.set_external_data(t, location=location, offset=offset, length=length)
        t.data_location = TensorProto.EXTERNAL
        return t

    t_w8 = make_ext_tensor(W8, TensorProto.INT8, [vocab, hidden], out_data, *offsets[W8])
    t_sc = make_ext_tensor(SC, TensorProto.FLOAT, [vocab], out_data, *offsets[SC])

    g.initializer.remove(emb)
    g.initializer.extend([t_w8, t_sc])

    shape_neg = helper.make_tensor("embed.shape_neg1", TensorProto.INT64, [1], [-1])
    shape_out = helper.make_tensor("embed.shape_out", TensorProto.INT64, [3], [1, -1, hidden])
    g.initializer.extend([shape_neg, shape_out])

    new_nodes = [
        helper.make_node("Reshape", ["input_ids", "embed.shape_neg1"], ["embed.ids_flat"], name="embed_ids_flat"),
        helper.make_node("Gather", [W8, "embed.ids_flat"], ["embed.q"], name="embed_gather_q"),
        helper.make_node("Gather", [SC, "embed.ids_flat"], ["embed.s"], name="embed_gather_s"),
        helper.make_node("DequantizeLinear", ["embed.q", "embed.s"], ["embed.deq"], name="embed_deq", axis=0),
        helper.make_node("Reshape", ["embed.deq", "embed.shape_out"], [out_name], name="embed_reshape_out"),
    ]
    idx = list(g.node).index(emb_node)
    g.node.remove(emb_node)
    for j, nd in enumerate(new_nodes):
        g.node.insert(idx + j, nd)

    onnx.checker.check_model(m, full_check=False)  # external refs resolve: CWD must be artifacts/
    # external .data is already written by this script; serialize the graph proto directly
    # (onnx.save_model in 1.23 insists on rewriting external tensors it did not create)
    with open(out_onnx, "wb") as f:
        f.write(m.SerializeToString(deterministic=True))
    print(f"[saved] {out_onnx} ({os.path.getsize(out_onnx)/1e6:.1f} MB graph + {total/1e6:.1f} MB data)")

    # ---- live smoke test: run the reduced graph on a real row via ORT ----
    import onnxruntime as ort
    so = ort.SessionOptions(); so.intra_op_num_threads = 2
    sess = ort.InferenceSession(out_onnx, sess_options=so, providers=["CPUExecutionProvider"])
    ids = np.zeros((1, 128), dtype=np.int64); mask = np.zeros((1, 128), dtype=np.int64)
    ids[0, :4] = [5, 10, 15, 20]; mask[0, :4] = 1
    out = sess.run(None, {"input_ids": ids, "attention_mask": mask})
    print(f"[smoke] reduced graph runs: scam_prob={float(out[0][0]):.6f} risk={float(out[2][0]):.2f}")

if __name__ == "__main__":
    main()
