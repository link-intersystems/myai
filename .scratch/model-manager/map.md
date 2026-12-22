# Model manager

Label: wayfinder:map

## Destination

A spec at `.scratch/model-manager/spec.md`, ready to split into implementation tickets. It covers a **model manager** on the page of an Ollama or Strata service: it lists the **installed models** with their sizes, installs and removes models whether or not the service is running, and shows the free and total disk space of the partition that holds the model storage. The service's own model selection marks which models are installed.

## Notes

- Domain: myai app (`server/app/`), hexagonal. ADR 0002 (plugins decide, core acts), ADR 0003 (plugin pages). Terms: **Installed model**, **Model manager**, **Available model**, **Fixed/Open model selection** (`GLOSSARY.md`).
- Grilling tickets: call the skills "grilling" and "domain-modeling".
- Research findings go to `research/NN-<slug>.md` in this directory. They are not committed by agents.
- Settled while charting:
  - There is one model manager per service, as a section of the service page.
  - Installed models can be removed.
  - Strata keeps its fixed model selection. The model manager pre-installs models so that choosing one and restarting doesn't wait for a download.
  - Disk space: free and total space of the partition holding the model storage (a host path, or Docker's volume root for a named volume), plus the size of each installed model.
  - An admin can switch the model manager on and off per service on its settings page; it is on by default.
  - Only Ollama and Strata get one. The plugin API extension is optional, so other service types have none.
  - "Installed" is marked only on the service's own pages: Strata's model suggestions and Ollama's install suggestions.
  - Installs run as background jobs: they show progress, can be cancelled, and keep going when the user leaves the page.
  - While the service runs, installs go through its own API (Ollama `pull`). While it is stopped, they run in a task container (precedent: Ollama quantization). Strata has no such API, so it runs its installer by exec (see the plugin API ticket).
- Existing code: Ollama storage `/root/.ollama/models` (`plugins/ollama/.../ModelsStorage.java`, host path `models-path` or volume `models`); Strata storage `/data` (`StrataServiceType`, host path or volume `data`); task container: `plugins/ollama/.../QuantizeTask.java`.

## Decisions so far

<!-- one line per resolved ticket: [title](issues/NN-slug.md): gist -->
- [How does Strata store and download models in its data directory?](issues/01-strata-model-storage.md): downloads only at start via its installer (`setup.py --no-start`, runnable alone); installed = `/data/install/strata-<tag>.json` + the files it names; no model API, no remove command; task containers need network.
- [How can Ollama models be listed, pulled and removed without the running service?](issues/02-ollama-offline-models.md): no offline CLI; while stopped run `ollama serve` in a networked task container and use the same API (`/api/tags`, `/api/pull`, `/api/delete`); one writing Ollama per storage at a time (in-process locks only, startup prune after 1 h).
- [How can the app measure the free and total space of a service's model storage?](issues/03-disk-space-of-storage.md): no direct view and no Docker API for free space; `df -P -k <path>` by exec in the running service, or a short task container with its mounts when stopped (already allowed calls); cache 30-60 s.
- [What does a service type tell the core so that the core can run its model manager?](issues/04-plugin-api-model-manager.md): optional `ModelManagement` (API 1.16); the plugin gives argv commands plus output parsers for list/install/remove, and the core runs them by exec while running or in a networked task container while stopped; `InstalledModel(name, size, complete)`; core-run `df` on the plugin's storage path; cached list passed to plugin templates; replaces Ollama's pull/delete controls.
- [How do installs and removals interact with starting, stopping and the selected model?](issues/05-conflicts-and-lifecycle.md): installs hand over between task container and exec on start/stop/restart; one operation at a time per service, rest queued; Strata's selected model can't be removed; in-use Ollama models removed after confirmation naming routes; no pre-check, warn below 10 % free; switching off or deleting cancels all.
- [How should the model manager section look and behave on the service page?](issues/06-model-manager-ui-prototype.md): variant C of the prototype: disk bar of model segments plus a legend as the list, a detail card per model with Resume/Remove, a dropdown install field marking installed models, operations listed under it; the bar's scale is left to the spec.
- [Who may install and remove models?](issues/07-who-may-manage-models.md): every logged-in user may install, remove and cancel (also others' operations); operations show who started them, with no lasting record and no audit log; only admins may change the on/off switch.
- [What happens to operations on an app restart, how do Ollama variants fit in, and how is the disk bar scaled?](issues/09-restart-variants-and-scale.md): core-owned in-memory per-service queue; a restart loses operations, leftover task containers are removed, a running exec finishes; variants/quantize stay on the panel but variants are listed and removed in the manager; the bar spans model storage (`du`) plus free space, other data as text, with minimum segment widths.
- [Write the model manager spec](issues/08-write-spec.md): [spec.md](spec.md), with five implementation slices.

## Not yet specified

## Out of scope

- Browsing or searching remote model registries (Ollama library, Hugging Face): the user types a name or picks from the existing suggestions.
- A global model manager across services.
- Marking installed models in route pickers.
- Model managers for other service types (openai-compatible, generic, ...).
