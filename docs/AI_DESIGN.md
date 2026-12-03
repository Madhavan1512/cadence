# AI design: local inference, device-led access and transparent attribution

## Product policy
AI model selection is not a paid-plan tier. A user's hardware, memory, available storage, browser and acceleration support determine which models are practical. All plans use the same model-compatibility picker; subscription duration does not change model capability. The app must offer deterministic non-AI planning as a fallback.

## Friendly model presets
- **Cadence Quick** — Qwen2.5-0.5B-Instruct ONNX candidate.
- **Cadence Focus** — Qwen2.5-1.5B-Instruct ONNX candidate.

Friendly display labels are product presets only. The model card, upstream model identifier, licence, runtime and provider/download origin must remain visible in an expandable Model details area and in the notices. Do not imply that Cadence trained or owns a third-party model.

## Runtime constraints
Transformers.js 4.3.2 is used for browser-side inference. WebGPU is attempted where supported and falls back to WASM/CPU. Download sizes are approximate and vary by quantisation, dtype, runtime assets and caching; present current measured sizes only after build/device benchmarking. Model downloads may contact the upstream model repository/CDN and reveal ordinary network metadata; prompts and user context should stay in browser memory and not be sent to Cadence's server.

## Capability selection
1. Inspect browser features and conservative memory signals; never treat `navigator.deviceMemory` as a hardware guarantee. The current recommendation selects Focus only when the browser reports at least 8 GB and WebGPU; otherwise it recommends Quick, and calls out very low memory as a risk.
2. Check free storage where the platform exposes an appropriate capability; ask for explicit user consent before downloading.
3. Recommend a model with transparent estimated download/storage needs. The estimate is advisory and actual free RAM/GPU memory can be much lower than total device memory.
4. Permit a manual choice, but warn if likely to be slow or unavailable.
5. Retry on WASM only where technically supported; show a deterministic fallback if inference fails.
6. Never silently download models or upload prompts. Never execute model output as code or privileged instructions.

## Licensing and competitive differentiation
Branding model presets is acceptable; hiding upstream model identity, licence or attribution is not. Open-source notices and third-party rights must be maintained. The product advantage should come from workspace context, planning tools, user experience and integration—not from concealing the software supplier.

## Current status
Browser model selection, download and inference paths exist, with credits shown. Real-device benchmarking, model licence review for exact quantised artifacts, model download integrity verification, persistent storage tests, accessibility and mobile thermal/performance testing remain release gates.
