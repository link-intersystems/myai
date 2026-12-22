# 11 Core model manager: queue, execution, caches, handover

Status: ready-for-agent
Blocked by: 10

Spec: [../spec.md](../spec.md), "Operations", "Listing and refresh", "Core (hexagonal)"

## What

An application service with an in-memory queue per service that runs the `ModelManagement` commands: by exec while the service runs, in a networked task container from the service's own `containerSpec` while it is stopped. It caches the installed list per service and `df`/`du` per storage (30–60 s), parses progress, and records who started each operation. It cancels and dismisses operations. It hands operations over on start, stop and restart; cancels them on switch-off and on service delete; and removes leftover labelled task containers on startup. The per-service on/off setting is on by default.

## Acceptance criteria

- [ ] One operation per service at a time; others queue in order and can be cancelled while waiting.
- [ ] Install refuses invalid names (plugin message), and complete or queued models ("Already installed." / "Already queued.").
- [ ] Cancel kills the exec or task container; installing again reruns the command.
- [ ] Start, stop and restart hand the running operation over without asking, showing "handing over…". Never are both a task container and the running service working on one storage.
- [ ] Removing Strata's selected model is refused. A model that is loaded or used by a route needs an explicit confirmation flag, and the routes using it are reported.
- [ ] Failed operations keep their last output lines until dismissed.
- [ ] Switching the model manager off or deleting the service cancels all its operations.
- [ ] On startup, task containers with the label `com.linkintersystems.myai.task` are removed.
- [ ] Tests with the port mocks for each of the above, running and stopped.
