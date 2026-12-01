#!/usr/bin/env python3
"""Sandbox-memory-safe INT8 dynamic quantization (two-pass fallback).

quantize_dynamic on the 1.9GB reduced model OOMs in the 4GB sandbox (single pass holds
model + conversion working set). Two passes via nodes_to_quantize:
  pass 1: quantize MatMuls [0 : n/2]   -> intermediate (external data save)
  pass 2: quantize MatMuls [n/2 : n]   -> final decision_model_int8.onnx
Pass-1 output (fp32 remainder + int8 half) is ~1.7GB on disk; pass 2 loads it (RAM peak
~1.9GB) and finishes. Same numerics as the one-shot canonical quantize_dynamic call.
"""
import argparse, gc, os, sys

def malloc_trim():
    try:
        import ctypes
        ctypes.CDLL("libc.so.6").malloc_trim(0)
    except Exception:
        pass

def matmul_names(model_path):
    import onnx
    m = onnx.load(model_path, load_external_data=False)
    return [n.name for n in m.graph.node if n.op_type == "MatMul" and n.name]

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--src", required=True)
    ap.add_argument("--out", required=True)
    args = ap.parse_args()

    from onnxruntime.quantization import quantize_dynamic, QuantType

    names = matmul_names(args.src)
    half = len(names) // 2
    part1, part2 = names[:half], names[half:]
    print(f"[int8-2pass] {len(names)} MatMuls -> pass1={len(part1)} pass2={len(part2)}", flush=True)

    mid = args.out + ".pass1.onnx"
    if not os.path.exists(args.out):
        if not os.path.exists(mid):
            print("[int8-2pass] pass 1 ...", flush=True)
            quantize_dynamic(args.src, mid, weight_type=QuantType.QInt8,
                             nodes_to_quantize=part1, use_external_data_format=True)
            gc.collect(); malloc_trim()
            print(f"[int8-2pass] pass1 wrote {mid} ({os.path.getsize(mid)/1e6:.0f} MB)", flush=True)
        print("[int8-2pass] pass 2 ...", flush=True)
        quantize_dynamic(mid, args.out, weight_type=QuantType.QInt8,
                         nodes_to_quantize=part2, use_external_data_format=True)
        gc.collect(); malloc_trim()

    total = sum(os.path.getsize(p) for p in (args.out, args.out + ".data") if os.path.exists(p))
    print(f"[int8-2pass] wrote {args.out} (+ external data): total {total/1e6:.1f} MB", flush=True)

    import onnx
    m = onnx.load(args.out, load_external_data=False)
    onnx.checker.check_model(m, full_check=False)
    print(f"[int8-2pass] reload check OK ({len(m.graph.node)} nodes)", flush=True)
    for p in (mid, mid + ".data"):
        if os.path.exists(p):
            os.remove(p)
            print(f"[int8-2pass] cleaned intermediate {os.path.basename(p)}", flush=True)

if __name__ == "__main__":
    main()
