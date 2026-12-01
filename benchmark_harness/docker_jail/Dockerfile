# Frugal Edge Decision-Model runtime jail — canonical reproducible container.
# Matches the 4GB-RAM Android target envelope (Phase 5 spec):
#   --memory 1.3g            hard OOM ceiling ~ free RAM on a 4GB phone under load
#   --cpus 1.5               throttled CPU quota (thermal/power governor)
#   --device-read-bps 90MB   cold-start model load from eMMC 5.1
# Build: docker build -t frugal-jail -f Dockerfile .
# Run:   ./run_strict_jail.sh
FROM debian:bookworm-slim

# Pinned toolchain (Phase-1 audit): onnxruntime 1.32.0, tokenizers match HF fast tokenizer
RUN apt-get update && apt-get install -y --no-install-recommends \
        python3 python3-pip libgomp1 curl ca-certificates \
    && rm -rf /var/lib/apt/lists/*

RUN pip3 install --no-cache-dir \
        onnxruntime==1.32.0 \
        numpy==2.1.3 \
        tokenizers==0.24.0

WORKDIR /jail
# Model + gold suite are bind-mounted read-only by run_strict_jail.sh:
#   /jail/model.onnx  /jail/tokenizer.json  /jail/gold_eval_suite.jsonl
COPY run_inference.py /jail/run_inference.py

# Non-root, no network at runtime (offline on-device simulation)
RUN useradd -m jailuser
USER jailuser

ENTRYPOINT ["python3", "/jail/run_inference.py"]
