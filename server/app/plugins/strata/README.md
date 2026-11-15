# myai-plugins-strata

Bundled plugin `strata` with the managed LLM service type `strata` on Strata's published image (`ghcr.io/niko1221/strata:0.2.2-rocm-gfx120x`), started with `run` and configured only through environment, so the entrypoint wrapper in Compose and the `containers/<container>.*` settings files go away.

- Fixed model selection: one model of the catalog (`StrataCatalog`, the `containers.models` of the old app) → `FAMILY` / `MODEL`; changing it takes effect on restart (a model not in Strata's data is downloaded then).
- Context → `CONTEXT`; parallel requests beside the first (0–7) → `PARALLEL` (+ 1).
- GPU roles: one role (main, helper) per assigned GPU, cards numbered in slot order → `GPU_ROLES` (`0=helper,1=main`); at least one GPU and one main are required. Only `/dev/kfd` and the assigned GPUs' render nodes are passed.
- API key (secret, generated for a new service) → `API_KEY`; the core authenticates with it (`BearerAuthenticated`).
- Data: a host path or a volume per service at `/data`; shm 2 GB, memlock unlimited, 2 minutes to stop.
- Web interface `web` ("Web UI", not exported by default; chosen on the service page): Strata's `/` at `/services/<id>/web/`, with the top bar at `?embed=true`, with the API key added by the core.
- Panel: `/v1/telemetry` (state, model, context, slots, speed, RAM, totals, per-GPU VRAM, load, temperature, power).
