# myai-plugins-ollama

Bundled plugin `ollama` with two managed service types on stock Ollama images (no custom image, no entrypoint wrapper):

| Type | Image (default) | Devices passed |
|---|---|---|
| `ollama-rocm`, Ollama (ROCm) | `ollama/ollama:0.40.16-rocm` | `/dev/kfd` and the render nodes of the assigned GPUs; none and `ROCR_VISIBLE_DEVICES=-1` without a GPU |
| `ollama-vulkan`, Ollama (Vulkan) | `ollama/ollama:0.40.16` | the render nodes of the assigned GPUs; `GGML_VK_VISIBLE_DEVICES=-1` without a GPU |

Settings (environment): image, context length (`OLLAMA_CONTEXT_LENGTH`), parallel requests (`OLLAMA_NUM_PARALLEL`), models loaded at once (`OLLAMA_MAX_LOADED_MODELS`), keep alive, flash attention, KV cache type, and the models host path (bind-mounted at `/root/.ollama/models`, e.g. `/ai/models/ollama-gpu`; empty = a Docker volume per service).

Panel of a running service: installed and loaded models (size, GPU share, context), delete, unload, and as background jobs with progress (streamed, so no request timeout cancels them): pull, load, and variants with another context size (`num_ctx`), prompt batch size (`num_batch`) and/or quantization (q2_K, q3_K_S/M/L, q4_K_S/M, q5_K_S/M, q6_K, q8_0, done by llama.cpp, from BF16/F16/F32 models; setting "Quantized variants", on by default); a button beside the name derives it from the model and the chosen settings (e.g. `qwen3:8b-128k-b512-q3_K_M`), which replace the `target base context` lines of the old `models-*.txt`. A pull or variant creation in progress can be cancelled with its × button (Ollama keeps the downloaded parts, so pulling again resumes); a load cannot, because Ollama reports nothing until it is done. A stopped service shows the pull form greyed out.

Load on startup: the power button beside an installed model marks it ("· load on startup" beside its name) or unmarks it, stored in the service setting `load-on-startup` (comma-separated model names; off for every model by default). Whenever myai starts the service, the plugin loads the marked models as background jobs (shown under "In progress") once Ollama answers (`ServiceListener.ready`).

Ollama quantizes only safetensors imports, so a quantized variant is made by llama.cpp instead: the plugin reads the model's GGUF blob, template, system prompt, `renderer`, `parser` and parameters from `/api/show`, runs `llama-quantize --allow-requantize` (library models keep some tensors, e.g. `output.weight`, already in q8_0) in a task container (`PageContext.runTask`, image setting "llama.cpp image", default `ghcr.io/ggml-org/llama.cpp:full`) on the service's models volume or host path, which writes the result into Ollama's blob store under its SHA-256 name, and then creates the variant with `/api/create` from that file (`files`) plus the copied fields and the new context length or batch size. The panel shows the progress in tensors; cancelling stops the container, which deletes its partial file. Only the language model is quantized: a vision projector is not taken over. A blob left by a failed create is removed by Ollama's prune at its next start.

Built by the `myai.plugin-conventions` build convention: one JAR with its manifest identity and its own dependencies (Jackson), which `boot` collects into `build/bundled-plugins`.
