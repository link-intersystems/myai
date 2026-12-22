# What does a service type tell the core so that the core can run its model manager?

Type: grilling
Status: resolved
Blocked by: 01, 02, 03
Parent: [Model manager](../map.md)

## Question

Following ADR 0002 (plugins decide, core acts), what optional plugin API does an `LlmServicePlugin` implement for the model manager? It has to cover listing installed models with sizes (service running or stopped), installing (through the service API, or as a `ContainerSpec` for a task container), progress parsing, cancelling, removing, locating the storage for the disk-space measurement, and supplying the "installed" marks to its model selection suggestions. Which plugin API version does it bump to?

Findings from research that this ticket has to account for:

- Task containers run with network `none` today, so an install task needs network access.
- Strata has no API to install models while running, so it needs either exec into the running container or a task container writing beside it.
- Ollama has no offline mode: a stopped service means `ollama serve` in a task container. Two Ollama processes must not share one storage.
- Disk space comes from `df` via exec or a task container.

## Answer

An optional interface `ModelManagement` (plugin API **1.16**), implemented by the service type next to `ManagedLlmServiceType`. The plugin decides and the core acts:

- **Commands:** the plugin describes list, install and remove as a command (argv in the service's image, model storage mounted) plus a parser for its output lines. For Ollama while stopped this is a script: `ollama serve &`, wait, then `ollama pull`/`rm`/list.
- **Where they run:** the core decides. While the service runs: exec in its container (Strata: `setup.py --yes --no-start` for another tag; Ollama: `ollama pull`/`rm`). While it is stopped: a task container from the service's own `containerSpec`, with the command replaced, no devices, no published ports, and **network access**.
- **Listing:** returns `InstalledModel(name, sizeBytes, complete)`. `complete = false` means an interrupted download, shown as "incomplete" with Install (resume) and Remove.
- **Install:** the plugin turns each output line into an optional progress (fraction plus a short text). The core cancels by killing the exec or task container, and installing again resumes the download.
- **Disk space:** the plugin names the storage path inside the container. The core runs `df -P -k <path>` the same way and parses it. Both images are Ubuntu and ship `df` (disk-space research).
- **Installed marks:** the core passes the cached `installedModels` names to the plugin's settings page and panel templates.
- **Refresh:** the core lists when the service page opens and after each install or remove. It caches the result per service and shows "listing…" while it waits.
- **Model names:** the plugin checks a typed name first (`Optional<String> invalidModelName(name)`), and the message shows next to the install field.
- **Ollama panel:** its existing pull and delete controls are replaced by the model manager. Variants and quantize stay on the panel.
