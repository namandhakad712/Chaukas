#!/usr/bin/env python3
"""Sandbox-memory-safe INT4 quantization (4GB-RAM fallback path).

The canonical path is quantize_int4_int8.py (fine on real hardware with >4GB RAM).
In this 4GB sandbox the canonical run OOM-dies at the final serialize step: python
protobuf does not return freed heap to the OS after initializer replacement, and
onnx.save materializes the whole ~450MB model as one serialize buffer on top.

This wrapper differs only in the save step:
  1. gc.collect() + malloc_trim(0) after q.process()  -> return freed heap to OS
  2. save_model_to_file(use_external_data_format=True) -> stream tensors to a .data
     file instead of one giant SerializeToString buffer
Numerics identical: same MatMulNBitsQuantizer(bits=4, block_size, accuracy_level=4).
"""
import argparse, ctypes, gc, os, sys

def malloc_trim():
    try:
        ctypes.CDLL("libc.so.6").malloc_trim(0)
    except Exception as e:
        print(f"[int4-safe] malloc_trim unavailable: {e}")

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--src", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--block", type=int, default=32)
    ap.add_argument("--symmetric", action="store_true")
    args = ap.parse_args()

    from onnxruntime.quantization.matmul_nbits_quantizer import MatMulNBitsQuantizer

    print(f"[int4-safe] {args.src} -> {args.out} (block={args.block}, symmetric={args.symmetric})", flush=True)
    q = MatMulNBitsQuantizer(args.src, bits=4, block_size=args.block,
                             is_symmetric=args.symmetric, accuracy_level=4)
    q.process()
    gc.collect(); malloc_trim()
    print("[int4-safe] process() done; trimmed heap; saving (external data, streamed)", flush=True)
    q.model.save_model_to_file(args.out, use_external_data_format=True)
    gc.collect(); malloc_trim()
    total = sum(os.path.getsize(p) for p in (args.out, args.out + ".data") if os.path.exists(p))
    print(f"[int4-safe] wrote {args.out} (+ external data): total {total/1e6:.1f} MB", flush=True)

    # quick loadability check in this same process (model already validated by save)
    import onnx
    m = onnx.load(args.out, load_external_data=False)
    onnx.checker.check_model(m, full_check=False)
    print(f"[int4-safe] reload check OK ({len(m.graph.node)} nodes)", flush=True)

if __name__ == "__main__":
    main()
