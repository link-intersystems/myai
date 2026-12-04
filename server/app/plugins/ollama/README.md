# myai-plugins-ollama

Bundled plugin `ollama` with two managed service types on stock Ollama images (no custom image, no entrypoint wrapper):

| Type | Image (default) | Devices passed |
|---|---|---|
| `ollama-rocm`, Ollama (ROCm) | `ollama/ollama:0.40.16-rocm` | `/dev/kfd` and the render nodes of the assigned GPUs; none and `ROCR_VISIBLE_DEVICES=-1` without a GPU |
| `ollama-vulkan`, Ollama (Vulkan) | `ollama/ollama:0.40.16` | the render nodes of the assigned GPUs; `GGML_VK_VISIBLE_DEVICES=-1` without a GPU |

Settings (environment): image, context length (`OLLAMA_CONTEXT_LENGTH`), parallel requests (`OLLAMA_NUM_PARALLEL`), models loaded at once (`OLLAMA_MAX_LOADED_MODELS`), keep alive, flash attention, KV cache type, and the models host path (bind-mounted at `/root/.ollama/models`, e.g. `/ai/models/ollama-gpu`; empty = a Docker volume per service).

Panel of a running service: installed and loaded models (size, GPU share, context), delete, unload, and as background jobs with progress (streamed, so no request timeout cancels them): pull, load, and variants with another context size (`num_ctx`), prompt batch size (`num_batch`) and/or quantization (`quantize`: q4_K_M, q4_K_S, q8_0, only from F16/F32 models; setting "Quantized variants", on by default), which replace the `target base context` lines of the old `models-*.txt`. A pull or variant creation in progress can be cancelled with its × button (Ollama keeps the downloaded parts, so pulling again resumes); a load cannot, because Ollama reports nothing until it is done. A stopped service shows the pull form greyed out.

Built by the `myai.plugin-conventions` build convention: one JAR with its manifest identity and its own dependencies (Jackson), which `boot` collects into `build/bundled-plugins`.
