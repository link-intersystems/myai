# Container file browser

Labels: wayfinder:map
Status: resolved (destination reached 2026-11-14)

## Destination

Admins can browse the container files of any managed LLM service (running or stopped) in myai, view text files and download any file, e.g. log files for debugging. The feature is built and merged, not just specified.

## Notes

- Domain: the myai app (`server/app/`), hexagonal; vocabulary in `GLOSSARY.md` (**Container files**). Plugins decide, the core acts (ADR 0002): this is a core feature for every managed LLM service, no plugin capability.
- Execution is carried into this map: once the decision tickets are resolved, implementation tickets graduate from the fog and are worked here too (skills `tdd`, `implement`; repo conventions in `CLAUDE.md`, `.sandbox/config/claude/CODING_CONVENTIONS.md`, `TESTING.md`).
- Settled while charting (2026-11-14):
  - Read-only: browse, view, download. No upload, edit or delete.
  - Admins only (`/users` rules), because it exposes everything in the container.
  - Works on running and stopped containers; "no container" when none exists.
  - UI: a "Files" link on the service page and in the dashboard card details opens `/services/{id}/files?path=/`, one directory per page with breadcrumbs (layout: see the page-look decision); a shortcut to the container's working directory.
  - Viewer: text files inline, tail-first (last N KB, "show from the start" toggle; N decided later); every file, text or binary, can be downloaded.
  - Admin switch "Allow browsing container files" on `/users`, on by default (fieldset "Container files", which also holds the listing budget).
- Every session: read `GLOSSARY.md`; call the `grilling` and `domain-modeling` skills for grilling tickets.

## Decisions so far

- [How can the core list a directory and read a file of a container through the Docker API?](issues/01-docker-mechanism-for-listing-and-reading.md): `GET …/archive` through docker-java's raw HTTP client (works stopped, streams files, stat via the header then abort); listing a directory costs its whole subtree; exec only on running containers; proxy needs `archive` in `-allowGET`.
- [How do the file browser page and the file viewer look?](issues/03-file-browser-page-prototype.md): split view (variant B): compact list (name, size) on the left, sticky preview with download on the right, stacking on phones.
- [How does the browser list a directory: archive with a budget, exec, or both?](issues/04-directory-listing-strategy.md): exec (`find`/`tail`, no shell) on running containers, archive with an admin-set budget (default 5 s / 1 GB) as fallback, partial listings marked incomplete; downloads unbudgeted.
- [How do the ports and domain types for container files look?](issues/02-container-files-ports-and-domain.md): out `ContainerFilesPort` (adapter picks exec/archive); in `BrowseContainerFilesPort`, `DownloadContainerFilePort`, `ContainerFilesSettingsPort`; domain `domain/containerfile` (`ContainerPath`, `DirectoryListing`, `ReadBudget`, sealed `FilePreview`); failures as page states; admin-only in `AuthenticationFilter`.
- [What are the viewer's limits: tail size, text or binary, very large directories?](issues/05-viewer-limits.md): admin settings for preview size (default 256 KB) and entries shown (default 1 000, then "N more not shown"); text = no NUL and valid UTF-8.
- [Build: browse and view container files through the archive call](issues/06-slice-browse-through-archive.md): built and green; split-view page, settings on `/users`, archive adapter verified against real Docker; download and exec follow.
- [Build: download container files](issues/07-slice-download.md): built and green; streamed download endpoint with Download button, verified against real Docker.
- [Build: list and tail through exec on running containers](issues/08-slice-exec-fast-path.md): built and green; exec `find`/`stat`/`tail` on running containers with archive fallback, checked with busybox and GNU tools.

## Not yet specified


## Out of scope

- Plugin-suggested shortcuts to interesting paths (e.g. Ollama's log directory): the destination is reached without them; a fresh effort if wanted (decided 2026-11-14).

- Writing to container files (upload, edit, delete): the feature is read-only.
- Downloading whole directories as an archive: size risk.
- Live follow (`tail -f`) of a file; the service page already streams the container's stdout log.
