# 05 Container lifecycle

Status: needs-triage
Blocked by: 04

Spec: [../spec.md](../spec.md)

## What

The core creates, starts, restarts, stops and removes managed LLM services' containers from the plugin's `ContainerSpec` (ADR 0001): private network, ownership labels, recognising its containers after its own restart, never touching others. Device conflict warning with stop-other / start-anyway / cancel; restart required state; log streaming. Docker reached through the socket proxy with the widened allow-list.

## Acceptance criteria

- [x] Start/stop/restart/remove of a managed LLM service with a fake plugin against a real Docker daemon.
- [x] Starting a service that shares a device with a running one warns and offers the three choices.
- [x] Changing settings of a running service shows restart required until restarted.

## Comments

- Implemented in `server/app/`: plugin API `ManagedLlmServiceType`, `ContainerSpec` (+ `Builder`), `ContainerVolume`; `ContainerRuntimePort` with docker-java adapter `adapter/out/docker`; `LlmServiceLifecyclePort` (start with `ConflictResolution` ASK / STOP_CONFLICTING / START_ANYWAY, stop, restart), `FollowLlmServiceLogsPort`; state and "restart required" in the list and on the service page; conflict page; log stream as server-sent events; removing a service removes its container.
- Restart required = the running container's fingerprint label (SHA-256 of the spec incl. secrets) differs from the spec the plugin returns now; no extra state. Start reuses an unchanged stopped container, otherwise replaces it.
- A service with a missing device, or whose plugin is gone, cannot start (409); a service whose plugin is gone can still be stopped and removed.
- The Docker integration test ran against the sandbox's Docker 29.9.3 with a locally built `myai-test/busybox:1` (no registry access here); everything else uses the in-memory `ContainerRuntimePortMock`.
- Not yet: the network is not created by the app (Compose, issue 13); long operations (image pull, 2-minute stop) block the request; Docker errors show as a 500 page; socket proxy allow-list in issue 13 (calls listed in the adapter README).
