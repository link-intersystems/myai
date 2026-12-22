# How do installs and removals interact with starting, stopping and the selected model?

Type: grilling
Status: resolved
Blocked by: 01, 02
Parent: [Model manager](../map.md)

## Question

Decide the behaviour for:

- starting the service while a task container installs into its storage, and stopping it while an install runs through its API (hand over, cancel, or block?);
- removing Strata's selected model, or an Ollama model that is loaded or used by a route;
- installing while the disk is almost full (warn before, fail cleanly);
- two installs on the same service at once (queue or run in parallel?);
- the model manager being switched off while an install runs.

## Answer

- **Handover:** an install moves with the service's state, without asking the user.
  - Starting the service: the core stops the task container first, starts the service, then reruns the install by exec, which resumes the download.
  - Stopping it: the same in the other direction.
  - Restarting it: exec, then task container, then exec.
  - The progress shows "handing over…". So only one Ollama ever uses a storage.
- **One operation at a time per service:** installs and removes queue in order, and a queued one can be cancelled. This also prevents two task containers on one storage.
- **Strata's selected model:** Remove is disabled, with the hint "selected; choose another model first".
- **Model in use (loaded, or named by a route):** Remove is allowed after a confirmation that names the routes using it.
- **Disk full:** no size check before installing. The free space shows a warning colour below 10 % free, and a failed install shows its last output lines next to the job.
- **Strata's own download at start:** the model is listed as "incomplete" while it downloads. It is not a model manager job.
- **Switching the model manager off** (after a confirmation) **or deleting the service** cancels the running and queued operations.
