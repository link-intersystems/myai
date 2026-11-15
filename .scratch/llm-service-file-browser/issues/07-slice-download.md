# Build: download container files

Type: task
Status: resolved
Blocked by: 06
Parent: [Container file browser](../map.md)

## Question

`DownloadContainerFilePort` and `ContainerFilesPort.download` (archive, streamed in constant memory, no budget, `Content-Disposition` with the file name, `Content-Length` from the stat), the Download button in the preview, 404 when the feature is off. Done when `./gradlew build` passes, including a test that a large file streams without being held in memory.

## Answer

Built test-first, 2026-11-14; `./gradlew build` passes. Seams agreed with the user: download component, Docker integration, boot semi-integration.

- Ports: out `ContainerFilesPort.download(container, file, FileSink)`; in `DownloadContainerFilePort`, `DownloadSink`, `ContainerFileNotFoundException` (404).
- Application: `DownloadContainerFilePortImplementor`; service/settings/container lookup shared with browsing in `ContainerFilesAccess`.
- Docker adapter: `ArchiveFile.copyTo` streams the tar entry (`transferTo`) with the entry's size; symlinks followed, directories rejected. Verified against Docker: 20 MB arrive in chunks of at most 1 MB with the size before the first byte, symlink target downloaded, directory refused.
- Web: `GET /services/{id}/files/download?path=` (admin-only by the existing `/services/*/files/**` rule), `application/octet-stream`, `Content-Length`, `Content-Disposition` via `AttachmentHeader` (plain `filename`, plus RFC 5987 `filename*` for non-ASCII names); 404 when switched off or missing; Download button in the preview; the head-instead-of-tail note now ends "or download it."
