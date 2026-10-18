# MYAI server — Ollama model comparison

Hardware: **2 × ASUS Turbo Radeon AI PRO R9700 (32 GB each, 64 GB aggregate VRAM)**.

| Model | Ollama name | Thinking | Model size | Estimated VRAM (8K–16K context) | GPUs |
|---|---|---|---:|---:|---|
| Qwen3.6 35B-A3B | [`qwen3.6:35b`](https://ollama.com/library/qwen3.6:35b) | Yes | 23–24 GB | 25–30 GB | 1 |
| Qwen3.6 27B | [`qwen3.6:27b`](https://ollama.com/library/qwen3.6:27b) | Yes | 18–19 GB | 20–25 GB | 1 |
| Qwen3.8 27B | [`qwen3.8:27b`](https://ollama.com/library/qwen3.8:27b) | Yes | ~18 GB | 20–24 GB | 1 |
| Qwen3-Coder-Next 80B-A3B | [`qwen3-coder-next`](https://ollama.com/library/qwen3-coder-next) | No | 52 GB | 54–59 GB | 2 |
| DeepSeek-R1 70B | [`deepseek-r1:70b`](https://ollama.com/library/deepseek-r1:70b) | Yes | 43 GB | 46–52 GB | 2 |
| GPT-OSS 20B | [`gpt-oss:20b`](https://ollama.com/library/gpt-oss:20b) | Yes | 14 GB | 16–19 GB | 1 |
| GPT-OSS 120B | [`gpt-oss:120b`](https://ollama.com/library/gpt-oss:120b) | Yes | ~65 GB | 68–75 GB | 2 + CPU |
| Qwen3-Coder 30B-A3B | [`qwen3-coder:30b`](https://ollama.com/library/qwen3-coder:30b) | No | 19 GB | 21–25 GB | 1 |
| Devstral 24B | [`devstral:24b`](https://ollama.com/library/devstral:24b) | No | 14 GB | 16–21 GB | 1 |
| Qwen2.5-Coder 32B | [`qwen2.5-coder:32b`](https://ollama.com/library/qwen2.5-coder:32b) | No | 20 GB | 22–27 GB | 1 |
| Codestral 22B | [`codestral:22b`](https://ollama.com/library/codestral:22b) | No | 13 GB | 15–19 GB | 1 |

**Notes**

- Qwen3.8 27B: official Ollama listing https://ollama.com/library/qwen3.8:27b (18 GB download, 256K advertised context, configurable thinking).
- Figures are approximate planning estimates, not measured VRAM usage on this server. Ollama tags and quantization variants should be verified before pulling.
- VRAM is **distributed across two GPUs**, not unified into one 64 GB pool.
- At 128K context or higher concurrency, the KV cache and runtime allocations may increase VRAM use significantly.
- The official GPT-OSS 120B MXFP4 model does **not** comfortably fit entirely inside 64 GB VRAM; ordinary Q2/Q3 GGUF releases largely retain the MXFP4 MoE experts. CPU offload is an option.
- GPT-OSS 120B official information: https://ollama.com/library/gpt-oss:120b
