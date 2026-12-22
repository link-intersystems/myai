# What happens to operations on an app restart, how do Ollama variants fit in, and how is the disk bar scaled?

Type: grilling
Status: open
Blocked by:
Parent: [Model manager](../map.md)

## Question

- **App restart:** what happens to running and queued operations when the myai app restarts? Are they lost, resumed, or is the orphaned exec or task container cleaned up? Installs resume their downloads, so rerunning them is cheap. And how are operations tracked in the core: reuse `PageContext.runTask` (synchronous, panel only) or a new job model?
- **Ollama variants and quantize:** creating a variant or a quantized copy writes to the same storage. Does it go through the model manager's per-service queue? Do variants show as installed models (with their own size)?
- **Disk bar scale (variant C):** the prototype stretches the bar ×20. Should the bar show models plus free space only, or the whole partition with "other" data, or something else?
