# What happens to operations on an app restart, how do Ollama variants fit in, and how is the disk bar scaled?

Type: grilling
Status: resolved
Blocked by:
Parent: [Model manager](../map.md)

## Question

- **App restart:** what happens to running and queued operations when the myai app restarts? Are they lost, resumed, or is the orphaned exec or task container cleaned up? Installs resume their downloads, so rerunning them is cheap. And how are operations tracked in the core: reuse `PageContext.runTask` (synchronous, panel only) or a new job model?
- **Ollama variants and quantize:** creating a variant or a quantized copy writes to the same storage. Does it go through the model manager's per-service queue? Do variants show as installed models (with their own size)?
- **Disk bar scale (variant C):** the prototype stretches the bar ×20. Should the bar show models plus free space only, or the whole partition with "other" data, or something else?

## Answer

- **Tracking:** the core owns the operations. A per-service queue lives in memory in the application layer, runs the plugin's commands by exec or task container, and keeps progress and who started each one. The model manager uses neither `PageContext.runTask` nor a plugin-side job model (`OllamaJobs`).
- **App restart:** running and queued operations are lost.
  - On start, the core removes leftover task containers labelled `com.linkintersystems.myai.task`.
  - An exec still running in a service is left to finish (Docker can't kill an exec), and its model shows as "incomplete" with Resume until then.
  - Install commands must be safe to run twice for the same model.
- **Ollama variants and quantize:** these stay on the Ollama panel with their own jobs, outside the queue (they only run while the service runs). Variants show in the model manager as installed models with their own size, and are removed there.
- **Sizes:** each model shows its size as `ollama list` does, shared blobs included. The bar's total is the measured space of the model storage: the core runs `du -sk <path>` alongside `df`, the same way. The segments are scaled to fit it.
- **Bar scale:** the bar spans the model storage plus the free space. Other data on the partition is shown as text ("other data 2.1 TB"). Each model segment has a minimum width so it stays clickable, and the legend gives the exact numbers.
