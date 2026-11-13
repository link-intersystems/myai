# 06 Ollama plugin

Status: needs-triage
Blocked by: 05

Spec: [../spec.md](../spec.md)

## What

Plugin `ollama` with two managed LLM service types, Ollama (ROCm) and Ollama (Vulkan), on stock images; open model selection (install, remove, load, unload, context-size variants), status card with loaded models and VRAM. Everything `server/ollama/entrypoint.sh` does moves into the plugin (spec, open question 4).

## Acceptance criteria

- [ ] An Ollama (Vulkan) service on GPU 0 only sees GPU 0; an Ollama (ROCm) one likewise.
- [x] Installing a model on the settings page makes it an available model.
- [ ] A CPU-only service runs without any GPU.

## Comments

- Implemented: plugin `plugins/ollama` (types `ollama-rocm`, `ollama-vulkan`), build convention `myai.plugin-conventions`, bundled into `boot/build/bundled-plugins`. Core additions for it: `ServiceConnection` (HTTP to the running service at `http://myai-<id>:<api port>`, `adapter/out/http`), `ServicePanel` (plugin-rendered panel + actions at `/services/{id}/actions/{action}`), `LlmServiceType.availableModels`, `HostMount` (bind mounts, for the existing model directories), `myai.docker.device-groups`.
- Verified only with a fake Ollama (plugin component test) and the in-memory runtime (boot semi-integration test with the real plugin JAR and real Thymeleaf). Not run against a real Ollama container: the sandbox cannot pull images. The first and third criterion need a check on the myai server; in particular whether ROCm sees only the GPUs whose render nodes are passed (plus `/dev/kfd`), which is the assumption here.
- Models: per service either a host path or a volume `myai-<service>-models`; two services can share a host path.
- Pulls run in the background inside the plugin; progress is lost when the app restarts.
