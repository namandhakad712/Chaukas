#!/usr/bin/env python3
"""Fix external-data location entries inside a .onnx proto (no data rewrite).

The reduce script recorded external tensor locations as 'artifacts/<file>.onnx.data'
(absolute-relative mix); ORT resolves them against the model's own directory,
producing artifacts/artifacts/... Rewrite each location to the bare filename.
"""
import sys, os
import onnx

path = sys.argv[1]          # e.g. artifacts/decision_model_reduced.onnx
data_name = os.path.basename(path) + ".data"

m = onnx.load(path, load_external_data=False)
fixed = 0
for t in m.graph.initializer:
    for e in t.external_data:
        if e.key == "location" and e.value != data_name:
            e.value = data_name
            fixed += 1
# serialize the proto directly — do NOT let save_model touch external data
with open(path, "wb") as f:
    f.write(m.SerializeToString())
print(f"fixed {fixed} location entries -> {data_name}")

# validate: ORT session only (mmaps external data; never full-load in python)
import onnxruntime as ort
s = ort.InferenceSession(path, providers=["CPUExecutionProvider"])
out = s.run(None, {
    "input_ids": [[1]*8],
    "attention_mask": [[1]*8],
})
print("ORT OK — outputs:", [(o.shape, o.dtype) for o in out])
