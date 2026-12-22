# How does Strata store and download models in its data directory?

Type: research
Status: resolved
Blocked by:
Parent: [Model manager](../map.md)

## Question

For the Strata image the plugin runs (`StrataServiceType`, env `MODEL`, `FAMILY`, storage `/data`):

- Where does it download a model from, and when (at container start, on first request)? Which tool does it use?
- What is the on-disk layout under `/data`, and how can you tell from the files which models (catalog key / family / size) are installed and complete, and how big each one is?
- Can a download be started without serving (a CLI or entrypoint mode), so a task container can install a model while the service is stopped? Does it report progress, and can it be cancelled and resumed?
- Does the running Strata expose an API to list, download or remove models?
- How do you safely remove a model, and what happens if the selected model is missing at start?

## Answer

- Strata downloads only at container start, before serving: the entrypoint runs `strata launch`, which runs its installer `setup.py --yes --no-start` (own Python downloader, pinned Hugging Face revisions, SHA-256 checked), then prepares a large "pack" (~40 GB) and the shared draft layer, then serves. A missing selected model is therefore downloaded at the next start.
- Layout: shards in `/data/Strata-data/models/<tag>/` with `.done` marks (`.part*` = incomplete), pack in `packs/<tag lower>/`, shared `mtp/` and mmproj, run config `/data/install/strata-<tag lower>.json`. A model is installed when its run config exists and every file it names exists; size = model folder + pack (shared files counted once).
- No API to list, download or remove models (`/v1/models` shows only the served one); no remove command; removal = delete those paths with the service stopped (assumption).
- No download-only entrypoint mode, but `setup.py --no-start` can be run directly in a task container (assumption, not run); progress lines `=== Step N ===` and `<file>: x / y GB (p%)`; stop is safe, downloads resume. No lock between processes.
- Surprise: core task containers run with network `none`, so a download task needs a network option.

Findings: [research/01-strata-model-storage.md](../research/01-strata-model-storage.md)
