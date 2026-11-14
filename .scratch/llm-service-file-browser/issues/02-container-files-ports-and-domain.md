# How do the ports and domain types for container files look?

Type: grilling
Status: resolved
Blocked by: 01, 04
Parent: [Container file browser](../map.md)

## Question

Given the Docker mechanism chosen in 01: which primary port(s) does the web adapter call (e.g. browse a directory, view a file, download a file), which secondary port reaches Docker (extend `ContainerRuntimePort` or a separate port), and which domain/port types carry paths, entries and file content (e.g. a strong path type that rejects relative paths), including how "no container", "not found" and "not readable" are reported?

## Answer

Decided with the user, 2026-11-14:

- **Secondary port** `ContainerFilesPort` (`port/out/container`, in-memory mock in the test-jar), implemented by the Docker adapter: `list(container, path, budget)` → `DirectoryListing`, `read(container, path, budget, part)` → `FilePreview`, `download(container, path, sink)`. The adapter picks exec or archive (decision of the listing-strategy ticket); the core only sees whether a listing is complete. `ContainerRuntimePort` stays unchanged.
- **Primary ports**, one per use case: `BrowseContainerFilesPort.browse(serviceId, directory, selectedFile)` → page model (service state, listing, preview); `DownloadContainerFilePort.download(serviceId, path, sink)` with sink `(fileName, size) -> OutputStream` (as web-interface forwarding); `ContainerFilesSettingsPort` (`settings()`, `change(settings)`: enabled + read budget) backed by `ContainerFilesSettingsRepositoryPort` (`container-files.json`).
- **Domain** `domain/containerfile`: `ContainerPath` (absolute, normalised `/a/./b/../c` → `/a/c`, rejects relative paths and NUL; `parent()`, `resolve(name)`, `segments()`); `ContainerFileEntry(name, kind DIRECTORY|FILE|SYMLINK|OTHER, size, modified, linkTarget)`; `DirectoryListing(entries, complete)`; `ReadBudget(Duration, long bytes)` validating 1–300 s and 16 MB–100 GB; sealed `FilePreview`: `Text(content, part TAIL|HEAD, totalSize)`, `Binary(size)`, `Empty`, `Unreadable(reason)`.
- **Failures:** no container, missing path, unreadable directory/file are states of the page model (note + link to `/`); unknown service → `LlmServiceNotFoundException` (404); feature off → 404 for page and download, "Files" links hidden; Docker unreachable → `ContainerRuntimeException`.
- **Admin only:** `AuthenticationFilter` treats `/services/*/files` and below as admin paths, like `/users`.
- **Glossary:** added **Read budget** and **Incomplete listing**.
