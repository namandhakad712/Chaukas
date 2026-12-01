#!/usr/bin/env python3
"""Phase 4b: quantization sweep — Candidate A (INT4 weight-only, block 32/128) and
Candidate B (INT8 dynamic).

INT4: onnxruntime MatMulNBitsQuantizer (bits=4, block_size, asymmetric RTN). Produces
MatMulNBits nodes — supported by ORT Mobile 1.32 CPU EP on ARM64 (verified in the AAR).
INT8: onnxruntime.quantization.quantize_dynamic (MatMulInteger + DynamicQuantizeLinear).

Outputs: artifacts/decision_model_int4_b32.onnx, decision_model_int4_b128.onnx,
         artifacts/decision_model_int8.onnx
"""
import argparse, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ART = os.path.join(ROOT, "artifacts")

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--src", default=os.path.join(ART, "decision_model_fp32.onnx"))
    ap.add_argument("--block", type=int, default=32, help="INT4 block size (32 or 128)")
    ap.add_argument("--symmetric", action="store_true")
    args = ap.parse_args()

    from onnxruntime.quantization.matmul_nbits_quantizer import MatMulNBitsQuantizer

    out_int4 = os.path.join(ART, f"decision_model_int4_b{args.block}.onnx")
    print(f"[int4] {args.src} -> {out_int4} (block_size={args.block}, symmetric={args.symmetric})")
    q = MatMulNBitsQuantizer(args.src, bits=4, block_size=args.block,
                             is_symmetric=args.symmetric, accuracy_level=4)
    q.process()
    import onnx
    onnx.save(q.model.output_model if hasattr(q.model, "output_model") else q.model.model, out_int4)
    print(f"[int4] wrote {out_int4} ({os.path.getsize(out_int4)/1e6:.1f} MB)")

    # INT8 dynamic candidate
    from onnxruntime.quantization import quantize_dynamic, QuantType
    out_int8 = os.path.join(ART, "decision_model_int8.onnx")
    print(f"[int8] {args.src} -> {out_int8}")
    quantize_dynamic(args.src, out_int8, weight_type=QuantType.QInt8)
    print(f"[int8] wrote {out_int8} ({os.path.getsize(out_int8)/1e6:.1f} MB)")

if __name__ == "__main__":
    main()
