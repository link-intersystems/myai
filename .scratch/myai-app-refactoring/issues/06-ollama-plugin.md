# 06 Ollama plugin

Status: needs-triage
Blocked by: 05

Spec: [../spec.md](../spec.md)

## What

Plugin `ollama` with two managed LLM service types, Ollama (ROCm) and Ollama (Vulkan), on stock images; open model selection (install, remove, load, unload, context-size variants), status card with loaded models and VRAM. Everything `server/ollama/entrypoint.sh` does moves into the plugin (spec, open question 4).

## Acceptance criteria

- [ ] An Ollama (Vulkan) service on GPU 0 only sees GPU 0; an Ollama (ROCm) one likewise.
- [ ] Installing a model on the settings page makes it an available model.
- [ ] A CPU-only service runs without any GPU.
