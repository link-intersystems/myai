# How can Ollama models be listed, pulled and removed without the running service?

Type: research
Status: resolved
Blocked by:
Parent: [Model manager](../map.md)

## Question

The Ollama storage is `/root/.ollama/models` (manifests + `blobs/sha256-*`, see `ModelsStorage`).

- How can the installed models and their sizes be read directly from the storage (manifest layout, shared blobs, how to count sizes without double counting)?
- How can a task container pull a model while the service is stopped (e.g. `ollama serve` in the background plus `ollama pull`), and how does it report progress (the `/api/pull` stream)? Can a pull be cancelled and resumed?
- How do you remove a model offline, including garbage-collecting unused blobs (`ollama rm` / `OLLAMA_NOPRUNE`)?
- Is it safe for two Ollama processes (the service and a task container) to use the same storage at the same time?

## Answer

- Ollama 0.40.16 stores manifests in `manifests-v2/<host>/<ns>/<model>/<tag>` (symlink to a manifest blob in `blobs/`), plus a legacy copy in `manifests/`, and manifest lists. Size = sum of layer + config sizes; shared blobs must be counted once (union of digests). Re-implementing the reader is possible but fragile, because the format changed in 0.40. Better read through Ollama.
- No offline CLI: `ollama pull/list/rm` are HTTP clients. When the service is stopped, run `ollama serve` in a task container (same image and storage, no GPUs) and call `/api/pull`, `/api/tags`, `/api/delete` on it: the same NDJSON progress, cancel by closing the request, resume from `-partial` files (verified in source and docs).
- `/api/delete` always removes the blobs no other manifest uses; `OLLAMA_NOPRUNE` only affects the startup prune (blobs and partials older than 1 h) and the cleanup after re-pulls.
- Two processes on one storage are not safe: locks are in-process only (races: same-blob partials, startup prune deleting a running pull's blobs, delete during pull). Allow one writer at a time.
- Surprise: core task containers use network `none`, so they can't pull and the core can't call their API. They need a network-attached variant.

Findings: [research/02-ollama-offline-models.md](../research/02-ollama-offline-models.md)
