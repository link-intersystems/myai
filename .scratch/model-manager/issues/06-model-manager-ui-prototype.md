# How should the model manager section look and behave on the service page?

Type: prototype
Status: resolved
Blocked by:
Parent: [Model manager](../map.md)

## Question

Prototype the model manager section of a service page: the installed model table (name, size, marks such as "selected"/"loaded"), the disk-space display, the install field next to the list (with suggestions that mark installed models), running jobs with progress and cancel, and removing with confirmation. What does it look like while the service is running and while it is stopped?

Settled in the plugin API ticket: models can show as "incomplete" (with resume and remove); "listing…" shows while a stopped service is listed; a name check message appears next to the install field; Ollama's pull and delete controls on the panel move here.
Settled in the lifecycle ticket: a queue of operations (cancellable while waiting), "handing over…" in the progress, Remove disabled with a hint for Strata's selected model, a confirmation naming the routes for models in use, a warning colour below 10 % free, and the last output lines of a failed install.

## Answer

**Variant C** of the prototype ([prototype/prototype-model-manager.html](../prototype/prototype-model-manager.html), `?variant=C`, a primary source that is not committed by agents):

- **Heading:** "Models", with the free and total space of the partition beside it (a warning colour below 10 % free).
- **Disk bar:** one coloured segment per installed model, next to the free space. The legend below it is the list of installed models, with size and the marks *incomplete*, *selected* and *loaded*.
- **Picking a model:** clicking a segment or legend entry opens a small detail card (name, size, marks) with **Resume** (when incomplete) and **Remove**. Strata's selected model has Remove disabled, with the hint "selected; choose another model first". Removing a loaded model, or one used by routes, asks for a confirmation in the card that names those routes.
- **Install:** a dropdown input below the bar, whose suggestions mark *✓ installed* or *incomplete*, plus an **Install** button. A name check message appears beside the button.
- **Operations:** listed under the install field. The running one shows a progress bar, a short text ("running in the service (exec)", "running in a task container", "handing over…") and Cancel. Queued ones show "waiting" and Cancel. A failed install shows its last output lines and Dismiss.
- **While stopped:** a note says that operations run in a task container. For Ollama, "listing…" shows while the task container starts.

Open for the spec: the prototype scales the bar ×20 so the models are visible on a 3.7 TB partition. The spec has to choose a real scale, for example models plus free space only, or a fixed scale per model.
