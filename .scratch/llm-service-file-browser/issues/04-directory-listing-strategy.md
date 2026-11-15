# How does the browser list a directory: archive with a budget, exec, or both?

Type: grilling
Status: resolved
Blocked by: 01
Parent: [Container file browser](../map.md)

## Question

Listing a directory through the archive call costs its whole subtree (see the answer of 01). Which listing strategy does the core use:

- archive only, reading tar headers until a byte/time budget runs out and showing the listing as incomplete (works on stopped containers, never on huge directories);
- exec (`find -maxdepth 1 -printf …`, no shell) on running containers, archive with a budget as fallback (fast, but needs exec in the socket-proxy allow-list, which lets the app run any command in any container, and tools in the image);
- something else?

And which budget, and what the page says when a listing is incomplete.

## Answer

Decided with the user, 2026-11-14 (facts from [research/01-docker-mechanism.md](../research/01-docker-mechanism.md)):

- **Listing, running container:** `exec` without a shell, argv `find DIR -mindepth 1 -maxdepth 1 -exec stat -c FORMAT -- {} +` (path as an argument).
- **Listing, fallback** (stopped container, missing tool, exec error or non-zero exit): `GET …/archive`, reading tar headers (depth-1 entries, contents skipped) through the raw `DockerHttpClient` until the budget runs out, then abort.
- **Incomplete listing:** show the entries found so far with "Listing incomplete: this directory is too large to read completely (stopped after N s)." plus "It is listed completely while the service runs." only where exec would apply. The partial list may miss arbitrary entries (tar order).
- **Tail-first view:** running: `tail -c N -- FILE`; otherwise stream the file through the archive within the same budget; if the budget runs out, show the start of the file with "Showing the first N KB: the end of this file can only be read while the service runs, or download it."
- **Download:** always streams the whole file, no budget.
- **Budget:** admin settings in the "Container files" fieldset on `/users`, next to "Allow browsing container files": "Stop reading a directory after … seconds" (1–300, default 5) and "… MB" (16–102 400, default 1 024); also used for the archive tail.
- **docker-proxy:** `-allowGET` gains `containers/{id}/archive` and `exec/{id}/json`; `-allowPOST` gains `containers/{id}/exec` and `exec/{id}/start` (rules in the research file); update the API list in `server/app/adapter/out/docker/README.md`.
