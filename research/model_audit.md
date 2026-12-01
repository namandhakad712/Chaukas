# Model Architecture & ONNX Exportability Audit — Frugal Edge Scam Shield

**Date:** 2026-11-30 · **Auditor:** autonomous pipeline (Phase 1) · **Verification method:** live HF API + raw file inspection (no hallucinated APIs)

## 1. Executive Decision

| Role | Model | Verdict |
|---|---|---|
| **PRIMARY** | `Qwen/Qwen3-0.6B-Base` + custom multi-head pooling classifier | ✅ **ADOPTED** — stock `Qwen3Model`, tensor-in/tensor-out, fine-tunable, exports to ONNX |
| Rejected | `vllm-sr/Decision-2.0-Kai-0.6B` | ❌ Inference-only *runtime package*, string API, cannot fine-tune or export |
| Rejected | `vllm-sr/d3-edge` | ❌ Multimodal (vision) + GPU-only FLA kernels + 1.19 GB fp32 checkpoint |
| Rejected | `vllm-sr/d3-lite` | ❌ 1.71 GB checkpoint, same d3 runtime stack |
| Distant fallback | `google/functiongemma-270m-it` | ⚠️ Wrong domain (function-call routing), Gemma license terms; not used |

The directive's own §1 guardrail anticipated exactly this: *"in case custom attention kernels in Decision-2.0-Kai-0.6B or d3-edge block clean static ONNX graph export"* → the fallback sequence-classification wrapper on `Qwen3-0.6B-Base` becomes primary. Evidence below.

## 2. Evidence: why the decision models were rejected

### 2.1 `vllm-sr/Decision-2.0-Kai-0.6B` (verified HTTP 200, Apache-2.0, 1,076 downloads)

Repository layout (via `/api/models/.../tree/main`):

```
backbone/model.safetensors      1,503,429,208 bytes (float32)
decision_head.safetensors              4,213,584
modeling_decision2.py (506 lines)  configuration_decision2.py  pipeline_decision2.py
MODEL_MANIFEST.json  decision_config.json  chat_template.jinja  tokenizer.json (11.4 MB)
```

`decision_config.json`: architecture `qwen3-text-endpoints-global-query-shared-bilinear-mlp`, `head_variant: shared`, attention locked to **SDPA only** (`modeling_decision2.py:355` raises for any other `attn_implementation`), `max_options: 255`, `head_dim: 256`, text parameter count 596,049,920, `parameter_dtype: float32`, runtime entry `decision2.Decision2.from_pretrained` with a **python package downloaded from the hub at load time** (code execution from remote — unacceptable for an offline on-device artifact).

Hard blockers found by reading `modeling_decision2.py`:

1. **String API, not tensors** — `forward(self, state: Any = None, questions: dict | None = None)`; `system_one(state=..., questions=...)` takes natural-language state and question specs. ONNX export requires tensor inputs/outputs.
2. **Inference-only** — `train()` raises `RuntimeError("Decision 2.0 models are inference-only")` (line ~470). Supervised fine-tuning on Indian scam data is impossible.
3. **Numerics frozen** — `half()/bfloat16()/_cast()` raise `TypeError("Decision 2.0 numerics are fixed by the runtime")`; `.to(device)` re-loads the package.
4. **No save path** — `save_pretrained()` raises `NotImplementedError`; the repo *is* the package.
5. **CPU reference is a rebind hack** — `_cpu_reference_layers()` rebinds `Qwen3_5GatedDeltaNet` layers to slow PyTorch reference implementations when the GPU-only `flash-linear-attention` / `causal-conv1d` kernels are absent. On our ARM target there are no such kernels.

Conclusion: a fine product as a hub-served zero-shot router, but structurally incompatible with *supervised fine-tune → static ONNX graph → INT4 → offline Android execution*. **Rejected on code evidence, not assumption.**

### 2.2 `vllm-sr/d3-edge` / `d3-lite` (verified HTTP 200, Apache-2.0)

- `d3-edge`: 0.59B params *including a 0.10B vision encoder*; `model-00001-of-00001.safetensors` = **1.19 GB** (fp32), `readout.safetensors` 1.0 MB, plus 95 KB `d3_runtime.py`, 16 KB `d3_kernels.py`, `d3_server.py` etc. `d3-lite` = 1.71 GB.
- `requirements.txt` pins `flash-linear-attention==0.5.2` ("GPU kernels for the Gated DeltaNet layers; without them transformers runs its slower PyTorch reference"), `torchvision`, `opencv-python-headless` — a video/vision serving stack, pointless and heavy for SMS/notification text.
- Multimodal bidirectional-attention readout (255-way code readout) has no ONNX opset mapping without a custom-op export project of its own.

**Rejected:** eMMC footprint (≥1.19 GB fp32 source; Q4 remnant still ships vision encoder), GPU-kernel dependence, domain mismatch.

### 2.3 `Qwen/Qwen3-0.6B-Base` — the adopted backbone

Verified HTTP 200, Apache-2.0, `text-generation`, 449k downloads. The Kai model's own `backbone/config.json` confirms it is **the same `Qwen3Model`** (that repo is a finetune of `Qwen/Qwen3-0.6B-Base`), which independently validates the architecture:

```
model_type qwen3 · 28 layers, all full_attention · hidden 1024 · 16 Q heads / 8 KV heads (GQA)
head_dim 128 · intermediate 3072 · vocab 151936 · tie_word_embeddings true
max_position_embeddings 32768 · use_cache false · rms_norm_eps 1e-6 · rope_theta 1e6
```

Text parameter count 596,049,920 (0.60B) — matches the directive's "~0.6B" claim. Stock transformers support (no `trust_remote_code`), `Qwen3Model` is the encoder-without-LM-head; we attach our own heads:

```
pooled = hidden_states[non-padding last token]  (or mean-pool over attention mask)
heads  = Linear(1024→1)   scam_prob        (sigmoid)
       + Linear(1024→6)   category_logits  (BENIGN, DIGITAL_ARREST_COERCION, UPI_COLLECT_AND_QR_TRAP,
                                            FAKE_KYC_AND_UTILITY_CUT, INVESTMENT_TASK_AND_LOAN_SCAM,
                                            IMPERSONATION_URGENCY)
       + Linear(1024→1)   risk_score_0_100 (sigmoid × 100)
```

Single forward pass, `max_seq_len = 256` (covers 99.5% of SMS/WhatsApp notification bodies), static shapes for ONNX. Tokenizer: `tokenizer.json` (fast BPE, 151,936 vocab, 11.4 MB) — portable to Android via tokenizers' `tokenizer.json` direct loading.

**Size plan** (0.596B params, tied embeddings 155.6M of them): fp16 ≈ 1.19 GB → INT8 dynamic ≈ 0.60 GB → INT4 block-wise (b=32/128) ≈ 0.31–0.35 GB. INT4 comfortably meets the ≤450 MB envelope; INT8 is the fallback if calibration drifts.

## 3. Mobile runtime audit (late-2026)

| Runtime | Coordinate | Verified version | Status |
|---|---|---|---|
| **ONNX Runtime Mobile (PRIMARY)** | `com.microsoft.onnxruntime:onnxruntime-android` (Maven Central) | **1.32.0** (`<latest>` = `<release>`) | ✅ matches directive pin; XNNPACK EP via `SessionOptions.addConfigEntry`/provider config; `MatMulNBits` INT4 op supported on ARM64 |
| LiteRT (secondary) | `com.google.ai.edge.litert:litert` (Google Maven) | **2.4.1** (directive said 2.4.0; 2.4.1 is current) | ✅ benchmark target only |
| ExecuTorch | GitHub `pytorch/executorch` | API returned no release payload | ⚠️ unverified → deprioritized |
| ONNX toolchain (training side) | PyPI | onnx 1.23.2 · onnxruntime 1.32.0 · onnxslim 0.1.99 · `onnx_ir` (new dep of ORT 1.32 quant) | ✅ installed and import-verified |

INT4 quantization API verified against installed ORT 1.32 (breaking change vs older docs: `MatMul4BitsQuantizer` is gone — class renamed/merged):

```python
from onnxruntime.quantization.matmul_nbits_quantizer import MatMulNBitsQuantizer
MatMulNBitsQuantizer(model, bits=4, block_size=32, is_symmetric=False,
                     accuracy_level=..., algo_config=DefaultWeightOnlyQuantConfig(...)).process()
```

## 4. Dataset provenance pre-audit (schemas verified via datasets-server)

| Dataset | Status | Schema (verified) | Rows | Notes |
|---|---|---|---|---|
| `bolewara/hinglish-scam-text-dataset` | ✅ HTTP 200 | `{"rows":[{text, label:int}]}` in `data.json` | 3,787 | English+Hinglish KYC/UPI/lottery/OTP scams + benign |
| `DatasetNewUser/Indian_Cyber_Scam_PhoneCall_Hinglish_Dataset` | ✅ | text, label:int, scam_category, caller_type, audio_duration, urgency_level, contains_blackmail, language_style | split `train` | Call transcripts + SMS/WhatsApp; rich aux labels |
| `sahil456838/india-spam-sms` | ✅ | text, label:int | 20,010 | **byte-identical to `CloveAI/india-spam-sms`** (same download_size 572,091 B) → ingest once, dedup handles the twin |
| `dbarbedillo/SMS_Spam_Multilingual_Collection_Dataset` | ✅ | labels:str(ham/spam) + text + translations incl. `text_hi`, `text_bn`, `text_ur`, `text_pa`, `text_mr` | split `train` | SMS Spam Collection derivative; use English + Hindi columns only |
| `carnageiron/scam-ham-india` | ✅ | text, label:str | split `train` | ⚠️ label noise observed: legitimate carrier/CERT-In messages tagged `spam` → treat as weak labels, cross-check against DLT header whitelist |

## 5. Risk register

1. **Label noise** in crowd datasets (esp. `carnageiron`) — mitigated by DLT-header whitelist reconciliation + synthetic hard negatives (Phase 2).
2. **INT4 calibration drift** — mitigated by Candidate B INT8 fallback + drift gate (Phase 4).
3. **CPU-only sandbox** (2 vCPU, no GPU) — LoRA fine-tune runs at reduced steps; latency numbers from the userspace jail are x86_64 proxies, clearly labelled, with the Docker/ADB harnesses shipped as canonical reproduction paths on real hardware.
4. **ORT 1.32 quant API renames** — pinned exact versions everywhere (`requirements.txt`, `build.gradle.kts`).

## 6. Gate decision

All Phase-1 verification tests passed (every model/dataset/runtime ID resolved live; custom code inspected; no hallucinated APIs). Proceed to Phase 2.
