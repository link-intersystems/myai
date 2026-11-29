# myai-plugins-strata

Bundled plugin `strata` with the managed service type `strata` on Strata's published image (`ghcr.io/niko1221/strata:0.2.2-rocm-gfx120x`), started with `run` and configured only through environment, so the entrypoint wrapper in Compose and the `containers/<container>.*` settings files go away.

- Fixed model selection: one model of the catalog (`StrataCatalog`, the `containers.models` of the old app) → `FAMILY` / `MODEL`; changing it takes effect on restart (a model not in Strata's data is downloaded then).
- Context → `CONTEXT`; parallel requests beside the first (0–7) → `PARALLEL` (+ 1).
- GPU roles: one role (main, helper) per assigned GPU, cards numbered in slot order → `GPU_ROLES` (`0=helper,1=main`); at least one GPU and one main are required. Only `/dev/kfd` and the assigned GPUs' render nodes are passed.
- KV format (int8, q4_0, k8v4, fp16; default int8) → `KV`.
- Engine tuning, all empty by default (Strata's own default): conversation cache (MiB), expert cache, layer split, pipeline windows, prefill, prefill pipe, prompt cache, prompt cache every, spec, spec min p → `STRATA_SET`. Only filled fields whose "passed" checkbox is checked (the default) are sent; an unchecked field keeps its value, for a Strata version that does not know the setting. so the arguments Strata's setup generated stay. Strata keeps `STRATA_SET` values in its preset in `/data`, so `PRESET` is named after the tuning (`myai-<hash>`) and a cleared field cannot linger. A layer split is only sent when it fits the assigned GPUs.
- API key (secret, generated for a new service) → `API_KEY`; the core authenticates with it (`BearerAuthenticated`).
- Data: a host path or a volume per service at `/data`; shm 2 GB, memlock unlimited, 2 minutes to stop.
- Web interface `web` ("Web UI", not exported by default; chosen on the service page): Strata's `/` at `/services/<id>/web/`, with the top bar at `?embed=true`, with the API key added by the core.
- Panel: `/v1/telemetry` (state, model, context, slots, speed, RAM, totals, per-GPU VRAM, load, temperature, power).
- Service messages on the dashboard: the same state, model, context, slots, speed, RAM and totals, plus the experts in VRAM from `/metrics` (`engine.expert_slots` of `engine.experts`) and one line per current request of `work.requests[]` with its state and context fill (its slot's `held_tokens` of the per-slot `model.context`; the prompt tokens while it has no slot).
