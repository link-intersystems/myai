# Spec: Model manager

Map: [Model manager](map.md). Terms: **Installed model**, **Model manager**, **Available model**, **Fixed/Open model selection** (`GLOSSARY.md`).

## Goal

An Ollama or Strata service page gets a **model manager**. It lists the service's installed models with their sizes, installs and removes models whether the service is running or stopped, and shows the free space of the partition that holds the model storage. The service's own model suggestions mark which models are installed. Strata keeps its fixed model selection: installing a model ahead of time only means choosing it and restarting doesn't wait for a download.

## Behaviour

### Feature switch and permissions

- Per service, on its settings page: **on by default**. Only admins see the switch as changeable; for other users it is read-only.
- Off: no model manager section, and no installed marks. Switching it off (after a confirmation) cancels the service's running and queued operations.
- Every logged-in user may install, remove and cancel any operation, including other users' operations ([who may](issues/07-who-may-manage-models.md)).
- Only service types that implement `ModelManagement` have a model manager (Ollama, Strata).

### The section (variant C of the [prototype](prototype/prototype-model-manager.html))

- **Heading:** "Models", with "*free* free of *total*" for the partition beside it. Below 10 % free, it shows a warning colour and "less than 10 % free".
- **Disk bar:** spans the measured model storage plus the free space, with one coloured segment per installed model, scaled to fit the measured storage. Each segment has a minimum width so it stays clickable. Other data on the partition is text only ("other data 2.1 TB").
- **Legend:** the list of installed models, each with its size and the marks *incomplete*, *selected* (Strata's chosen model) and *loaded* (Ollama).
- **Detail card:** clicking a segment or legend entry opens it, with name, size, marks, **Resume** (incomplete only) and **Remove**.
- **Install field:** a dropdown input below the bar, with the service type's suggestions marked *✓ installed* or *incomplete*, plus an **Install** button. The message from the plugin's name check appears beside the button.
- **Operations** (under the install field):
  - Running: progress bar, short text ("running in the service (exec)", "running in a task container", "handing over…"), "by *user*", **Cancel**.
  - Queued: "waiting", "by *user*", **Cancel**.
  - Failed: the last output lines, **Dismiss**.
- **While stopped:** a note says that operations run in a task container. For Ollama, "listing…" shows while the task container starts.
- **Installed marks** also appear in Strata's model suggestions on its settings page and in Ollama's suggestions. They come from the cached list, so no extra listing is needed.
- **Ollama panel:** its pull and delete controls are removed. Variants and quantize stay on the panel, with their own jobs. Variants appear in the model manager as installed models and are removed there.

### Listing and refresh

- The core lists when the service page opens and after every install or remove, and caches the result per service.
- `df` and `du` are cached per storage for 30–60 s, and refreshed during an install and after an install or remove. There is no background polling.
- Sizes: each model shows its own size (for Ollama as `ollama list` does, shared blobs included; for Strata the model folder plus its pack). The bar's total is the `du` of the storage.

### Operations

- **One operation per service at a time.** Others queue in order; queued ones can be cancelled.
- **Install:**
  - The name is checked first.
  - Already installed and complete, or already queued: "Already installed." / "Already queued."
  - Cancel kills the exec or task container. Installing again resumes the download.
  - No size check beforehand. A failed install shows its last output lines.
- **Remove:**
  - Strata's selected model: disabled, with the hint "selected; choose another model first".
  - A model that is loaded or named by a route: a confirmation in the detail card names the routes.
- **Handover** ([lifecycle](issues/05-conflicts-and-lifecycle.md)): an operation follows the service's state without asking, and the progress shows "handing over…".
  - Starting the service: the core stops the task container, starts the service, then reruns the operation by exec.
  - Stopping it: exec to task container.
  - Restarting it: both, one after the other.
  - So only one Ollama ever uses a storage.
- **Strata's own download at start:** when the selected model is missing, Strata's entrypoint downloads it. It shows as *incomplete*; it is not an operation.
- **Deleting the service** cancels its operations.
- **App restart** ([restart](issues/09-restart-variants-and-scale.md)):
  - Running and queued operations are lost.
  - On start, the core removes leftover task containers labelled `com.linkintersystems.myai.task`.
  - A running exec is left to finish, and its model shows as *incomplete* with Resume until then. Install commands must be safe to run twice.

## Design

### plugin-api 1.16 (`myaiPluginApiVersion` and `MyaiPlugin.API_VERSION` 1.15 → 1.16, backward compatible)

An optional interface `ModelManagement`, implemented by a `ManagedLlmServiceType` ([plugin API](issues/04-plugin-api-model-manager.md)). The plugin decides and the core acts:

- `String storagePath()`: the model storage inside the container (`/root/.ollama/models`, `/data`). The core runs `df -P -k` and `du -sk` on it.
- List: a command (argv) plus a parser of its output into `List<InstalledModel>`, where `InstalledModel(String name, long sizeBytes, boolean complete)`.
- Install: `command(name)` plus a parser of each output line into `Optional<ModelProgress(double fraction, String text)>`.
- Remove: `command(name)`.
- `Optional<String> invalidModelName(String name)`.
- Commands run in the service's image with its model storage mounted.
- Template variable `installedModels` (the cached names) for the plugin's settings page and panel templates.

### Where commands run (core)

- **Service running:** exec in its container (`ContainerExec`).
- **Service stopped:** a task container from the service's own `containerSpec`, with the command replaced, no devices, no published ports, and **network access**. Today's task containers have network `none`, so this needs a network option on `TaskContainer`.
- `df` and `du` run the same way. Both images are Ubuntu and ship them ([disk space](research/03-disk-space-of-storage.md)).
- All Docker calls are already on the `docker-proxy` allow-list (exec and task containers).

### Plugins

- **Ollama** ([research](research/02-ollama-offline-models.md)):
  - Running: exec the CLI (`ollama list`, `ollama pull`, `ollama rm`) against the service's own server.
  - Stopped: a script that starts `ollama serve &`, waits until it answers, then runs the same command.
  - The output must give parseable progress lines. *Check:* whether `ollama pull` without a TTY prints usable progress; otherwise the script reads the `/api/pull` NDJSON.
  - Never read manifests directly: the layout changed in 0.40.
- **Strata** ([research](research/01-strata-model-storage.md)):
  - List: read `/data/install/strata-<tag>.json` and check that the files it names exist (`.part*` means incomplete). Size = `models/<tag>/` plus `packs/<tag>/`, with shared `mtp/` and mmproj excluded.
  - Install: `setup.py --yes --no-start` for the tag. Progress comes from `=== Step N ===` and `<file>: x / y GB (p%)`.
  - Remove: delete the tag's model folder, pack and run config.
  - *Check:* `setup.py --no-start` run on its own in a task container, and removing a non-selected tag's files while Strata serves another (both are assumptions so far).

### Core (hexagonal)

- **Application:** a model manager service with an in-memory queue per service, holding the running operation, the queued ones and the failed ones (with "by *user*"). It owns cancel, the handover on start, stop and restart, the cancel on switch-off and on delete, the list cache and the `df`/`du` cache.
- **Start/stop:** the lifecycle (start/stop/restart) notifies the model manager so it can hand over.
- **Startup:** remove task containers that carry the task label.
- **Web:** the section's fragment and endpoints for install, remove, cancel and dismiss, plus a status endpoint that the section polls while operations exist. The switch is on the settings page, and the admin check sits in the controller, because settings pages are not admin-only.
- **Tests:** boot semi-integration tests with `RunningMyai` and the Docker port mocks: listing running and stopped, install with progress and cancel, handover on start and stop, the queue, Strata's selected model, the route confirmation, the switch, and cleanup after a restart.

## Implementation slices

1. **Plugin API 1.16:** `ModelManagement`, `InstalledModel`, `ModelProgress`. Network option for task containers.
2. **Core model manager service:** queue, exec or task container execution, list cache, `df`/`du`, handover with the lifecycle, startup cleanup, switch and delete cancel.
3. **Web section** (variant C) with endpoints, polling and the admin-only switch.
4. **Ollama `ModelManagement`:** CLI or script commands, parsers, installed marks in suggestions, pull and delete controls removed from the panel.
5. **Strata `ModelManagement`:** run-config listing, `setup.py --no-start` install, remove, installed marks in model suggestions.

Slice 2 depends on 1; 3 on 2; 4 and 5 on 2 (and on 3 for the marks in pages).

## Out of scope

- Browsing or searching remote model registries.
- A model manager across services.
- Installed marks in route pickers.
- Other service types.
- Persisting operations across app restarts.
