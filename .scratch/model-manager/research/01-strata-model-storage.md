# How Strata stores and downloads models in its data directory

Ticket: [01](../issues/01-strata-model-storage.md). Researched 2026-12-22.

**Sources.** Strata source at tag `v0.2.2` (commit `011c9e6`, 2026-10-21) of `https://github.com/niko1221/strata`, the release that `ghcr.io/niko1221/strata:0.2.2-rocm-gfx120x` (the plugin's default image, `StrataServiceType.DEFAULT_IMAGE`) is built from (`docs/DOCKER.md`, "Publishing the images": images are built per release tag from that release's engine packages). Spot checks against `main` (`7c98495`, 2026-12-21, latest tag `v0.2.37`). Files cited as `v0.2.2:<path>`. The myai plugin: `server/app/plugins/strata/`.

Legend: **[V]** verified by reading the source/docs named; **[A]** assumption or inference, not run.

## 1. Where, when and with what a model is downloaded

- **[V]** The container's default command `run` (the plugin passes `command(List.of("run"))`) runs `strata launch --no-tui --access lan --port 8080 --data-dir /data/Strata-data` plus flags from the environment (`MODEL`→`--model`, `FAMILY`→`--family`, `CONTEXT`, `PARALLEL`, `KV`, `GPU_ROLES`, `STRATA_SET`→`--set`, `PRESET`) (`v0.2.2:docker/entrypoint.sh`).
- **[V]** The download happens **at container start, before serving**, never on a request: `launch` checks whether an installed run config matches the choices; if not, it runs the installer `setup.py --yes --no-start --family F --model M [--context] [--vision] [--kv] [--data-dir] [--gpu-roles]` as a child process with `STRATA_CONTROL_INSTALL=1` (`v0.2.2:strata_cli/launch/runner.py`, `setup_args()` and the model step around line 735). Only then does it load and serve. The port opens only after download, preparation and load; the healthcheck has a 2 h start period (`v0.2.2:docker/Dockerfile`, `docker/healthcheck.sh`).
- **[V]** Tool: `setup.py`'s own Python downloader (`urllib.request`), parallel ranged GETs, from **Hugging Face** at pinned revisions (`HF_REVISIONS`), each file checked against a fixed size and SHA-256 (`REPO_PINS`); `HF_ENDPOINT` can name a mirror, ModelScope is an alternative source (`v0.2.2:setup.py` lines ~85-185, ~1976-2570). No `huggingface-cli`, no aria2.
- **[V]** Install steps printed by setup: `=== Step N: title ===`, 1 checking the PC, 2 choices, 3 Python packages, 4 engine (in the image: only located, never fetched), 5 **downloading**, 6 **preparing the model for Strata** (the "pack"), 7 writing the run settings (`v0.2.2:setup.py` lines 8076-8760).
- **[V]** The prepared pack is large (about 40 GB for IQ3_XXS), the draft layer (MTP) about 6 GB, fetched once; with vision the picture reader (mmproj, ~0.9 GB) too (`v0.2.2:docs/DOCKER.md`, "Files you already have"). Download sizes per model are in setup's `MODELS` table, e.g. IQ3_XXS 75.8 GB, IQ3_S 83.6 GB (`v0.2.2:setup.py` ~407-411).
- **[V]** Setup checks free space before step 5 (`shutil.disk_usage`), fails when less than what is still to fetch plus preparation, warns within an ~8 GB margin; a resumed download counts the `.part` bytes already there (`v0.2.2:setup.py` ~8590-8616).

## 2. On-disk layout under `/data`

**[V]** From `v0.2.2:docs/DOCKER.md` ("What is in the volume") and `docker/Dockerfile` (`STRATA_INSTALL_DIR=/data/install`, `XDG_STATE_HOME=/data/state`, `HOME=/data/home`), `setup.py`:

| Path | Content |
|---|---|
| `/data/Strata-data/models/<tag>/` | the GGUF shards of one model, e.g. `Qwen3.8-Flash-Next-GSQ-RCO-IQ3_S-00001-of-00002.gguf`, each with a finish mark `<file>.done`; while downloading `<file>.part`, `<file>.part.chunks`, `<file>.part.src` |
| `/data/Strata-data/models/<mmproj>` | the family's picture reader, beside the model folders (shared per family) |
| `/data/Strata-data/packs/<tag lowercased>/` | the prepared pack (`experts.bin`, `index.txt`, tokenizer) |
| `/data/Strata-data/mtp/` | the draft layer (`mtp-q2_0.gguf`, `mtp/rt/experts.bin`), **shared by all models** |
| `/data/install/strata-<tag lowercased>.json` | the run config ("run settings") of one installed model, plus `strata-<tag>.log` |
| `/data/state/` | presets (the plugin's `PRESET=myai-<hash>`), tuning, the API key |

- **[V]** `<tag>` = the family's tag prefix + the size: family `qwen` has prefix `""`, so `qwen/IQ3_S` → `IQ3_S`; `swift-`, `coder-`, `unsloth-`, `gyro-`, `qwen36-` etc. for the others (`v0.2.2:setup.py` ~567-632, `tag = fam["tag"] + model`). Shard names come from the family's `file` pattern (`model_file()`).
- **[V]** How to tell what is installed and complete: a run config `strata-*.json` exists **and** every file it names exists (`files_present()`, `v0.2.2:strata_cli/launch/runner.py`; `discovery.footprint()` reads the paths from its `args`: `--model/--native/--gguf`, `--pack`, `--mtp`, and `vision.mmproj`). A shard is complete when its `.done` mark exists (`setup.py` `done()`); a `.part` without `.done` is an interrupted download.
- **[V]** `strata models list --installed --output json` and `strata models inspect <id>` list/inspect the run configs (`v0.2.2:strata_cli/cli.py` `_models`); they need a container from the image to run (`docker run IMAGE strata models list ...`, entrypoint passes `strata ...` through). `main` adds `strata models explain` (where launch looks for a model's files and what it finds).
- **[A]** Size of one model = `du` of `models/<tag>/` + `packs/<tag lower>/`; `mtp/` and the mmproj are shared and must be counted once, separately. No Strata command reports sizes per model.
- **[A]** The catalog key → tag mapping is a table inside setup.py, and newer images add families (`main`: `qwen4-35b-a3b`, `hy4-flash`, `inkling-2-mini`, `.strata`/`.safetensors` files). Reading the run configs (which name the paths) is robust across versions; deriving folder names from the key is not.
- **[V]** The layout is unchanged on `main` (`/data/Strata-data/models/<model folder>/`, `docs/DOCKER.md` lines ~169-190).

## 3. Installing without serving (task container), progress, cancel, resume

- **[V]** No entrypoint mode "download only": `run`/`serve` always ends in serving; any other first argument is executed instead (`strata ...` → the Terminal CLI, anything else → `exec`) (`v0.2.2:docker/entrypoint.sh`, top).
- **[V]** `strata launch` has no download-only flag (`--plan` only prints, changes nothing) (`v0.2.2:strata_cli/launch/cmd.py`).
- **[V]** The installer itself has `--no-start` ("install only, do not start the model") and `--yes` (`v0.2.2:setup.py` ~7873-7875); launch always calls it that way. `setup.py` lives at `/opt/strata/terminal/setup.py` in the image (`packaging/package_terminal.py` `INSTALLER_FILES`).
- **[V]** `strata install` would hand over to `$STRATA_INSTALL_DIR/setup.py`, i.e. `/data/install/setup.py`, which does not exist in the image, so it fails with code 5 there (`v0.2.2:strata_cli/cli.py` `_install`).
- **[V]** In Control mode the engine is not needed to download and prepare ("A model can be downloaded and prepared before the engine is installed"); with `STRATA_NEED_ENGINE=1` it stops early when no engine matches, with `STRATA_ALLOW_NO_ENGINE=1` it only warns (`v0.2.2:setup.py` `control_engine_step`).
- **[V]** The installed config is reused only if context, KV format and vision match; the GPUs are not part of the match (they go into each launch's own config) (`desc_matches()`, `runner.py`). If they do not match, the next start runs setup again, which skips finished shards (`.done`) and an existing pack and MTP layer.
- **[A]** So a task container can be: the service's image and `/data` mount, entrypoint overridden, command `/opt/strata/terminal/python/bin/python3 /opt/strata/terminal/setup.py --yes --no-start --family F --model M --data-dir /data/Strata-data [--context C --kv K]`, env `STRATA_CONTROL_INSTALL=1 STRATA_INSTALL_DIR=/data/install PYTHONPATH=/opt/strata/terminal PYTHONNOUSERSITE=1` (what `runner.py` sets). Not run. Step 1 detects GPUs (through sysfs per the entrypoint's comment; passing `/dev/kfd` and the render nodes as the service does is safer) and the choices may shape the pack/config. Fallback that needs no internals: run the normal entrypoint with the new `MODEL`/`FAMILY` and a throw-away `PRESET` and stop the container when it reaches serving (wasteful: it loads the model onto the GPUs).
- **[V] Progress:** setup prints `=== Step N: title ===` and download lines `<file>: <done> / <total> GB (<pct>%)`; Strata's own parser is `tools/strata_mcp.py` `install_progress()` (regexes `=== Step (\d+): (.+?) ===` and `\s*(\S.*?): +([\d.]+) / ([\d.]+) GB \((\d+)%\)`, failures start with `[X]`). In the serving container the same appears in `docker logs` ("shows the percentage every few seconds", `docs/DOCKER.md` Troubleshooting).
- **[V] Cancel/resume:** stopping is safe; finished pieces are kept in `<name>.part.chunks`, a stopped download "continues where it stopped"; a `.part` from another URL/ETag is dropped (`setup.py` ~1976-2380). The entrypoint stops a download on SIGTERM by sending SIGINT to launch (`on_term`). Re-running skips finished steps.
- **[V]** No inter-process lock on the data folder in setup (only `threading.Lock` inside one download). **[A]** Two installers (or the service starting) on the same `/data` at once can corrupt `.part` files: the core must serialise them.

## 4. API of the running Strata

- **[V]** No model management API. The server serves exactly one model: `GET /v1/models` reports it, `POST /v1/load` / `/v1/unload` load/unload *that* model only (another `model` → 404), plus `/v1/status`, `/v1/telemetry`, `/v1/vram`, `/metrics`, `/health` (`v0.2.2:serve/server.py` ~6454-6600). Nothing lists, downloads or removes models. The myai plugin's `availableModels()` uses `/v1/models` (`StrataApi`), so it only ever sees the running model.

## 5. Removing a model; selected model missing at start

- **[V]** Strata has no remove command (v0.2.2 or `main`). `main` has `model_reset.py`, which removes a model's run config, start script, log and tuning presets but explicitly never weights, packs, draft layers or picture readers. `strata models move` moves all model files to another folder.
- **[A]** Safe removal, with the service stopped: delete `models/<tag>/`, `packs/<tag lower>/`, `/data/install/strata-<tag lower>.json` (+ `.log`); keep `mtp/` and the family's mmproj unless no model needs them. Take the paths from the run config (`footprint`) rather than from the key. While the service runs, deleting the served model's files frees no space until the engine closes them (Linux semantics) and may break a reload.
- **[V]** Selected model missing at start: launch finds no matching run config (or `files_present()` reports missing files) and runs setup, i.e. **downloads it at start**; the container stays "starting" until done (README of the plugin already says so). With `MODEL_PATH` set to a missing folder it stops instead (not used by the plugin). Not enough disk: setup fails with `[X] not enough free disk space ...`, launch exits non-zero, the container ends ("finished steps are not repeated", `entrypoint.sh`).

## Consequences for the model manager

- Installed models must be read from `/data/install/strata-*.json` plus the files they name (and `.done`/`.part` for incomplete ones); there is no API, so this works the same whether the service runs or not, but needs file access to `/data` (a short-lived container, see ticket 03).
- A Strata install is always "download + prepare a pack"; the pack step is long and silent (no percentage), so progress is step-based plus the download percentage.
- Installs while running cannot go through Strata's API: they would need a second process in the service container (`docker exec` of the `setup.py` command above; exec is already on the `docker-proxy` allow-list, `server/compose.yaml`) or a task container writing to the same `/data` while it serves. The map's "while running, installs go through its own API" does not hold for Strata.
- **[V] Surprise:** the core's task containers run with network `none` (`adapter/out/docker/.../TaskContainer.java` `NO_NETWORK`, `adapter/out/docker/README.md`). A download task needs internet access (Hugging Face), so the task mechanism needs a "network allowed" option (also for Ollama, ticket 02).
- **[V]** Stopping a service only stops its container, it is not removed (`LlmServiceLifecyclePortImplementor.stop`), and `GET /containers/{id}/archive` works on stopped containers (`adapter/out/docker/README.md`). So run configs and file listings of `/data` can be read through the stopped service container without starting anything.
