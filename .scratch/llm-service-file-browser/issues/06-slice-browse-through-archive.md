# Build: browse and view container files through the archive call

Type: task
Status: resolved
Blocked by: 05
Parent: [Container file browser](../map.md)

## Question

Tracer bullet, test-first (`tdd`), per the decisions of 01–05: domain `domain/containerfile`; `ContainerFilesPort` with its mock and the archive implementation (raw `DockerHttpClient`, read budget, incomplete listing, tail/head within the budget); `BrowseContainerFilesPort`; `ContainerFilesSettingsPort` + `container-files.json` and the "Container files" fieldset on `/users` (enabled, on by default, budget); the split-view page `/services/{id}/files` (03) with "Files" links on the service page and the dashboard card details; admin-only in `AuthenticationFilter`; `archive` in the docker-proxy `-allowGET` and the API list in `adapter/out/docker/README.md`; docs in `server/app/README.md`. Done when `./gradlew build` passes and the page works against the mocks in a boot semi-integration test.

## Answer

Built test-first, 2026-11-14; `./gradlew build` passes. Seams agreed with the user: domain units, browse component, Docker archive integration, file store, boot semi-integration.

- Domain `domain/containerfile`: `ContainerPath`, `ContainerFileEntry`/`ContainerFileKind`, `DirectoryListing`, `ReadBudget`, `ContainerFilesSettings` (enabled, budget, preview bytes, max entries, `DEFAULTS`), sealed `FilePreview`, `PreviewPart`, `PreviewDecoder` (text = no NUL + valid UTF-8, cut characters dropped).
- Ports: out `ContainerFilesPort` (`list`, `read`), `ContainerPathNotFoundException`, `ContainerFilesSettingsRepositoryPort` + mocks; in `port/in/containerfile`: `BrowseContainerFilesPort`, `ContainerFilesView`, `DirectoryView`, `FileView`, `ContainerFilesState`, `ContainerFilesSettingsPort`, `ContainerFilesDisabledException`.
- Application `application/containerfile`: `BrowseContainerFilesPortImplementor` (sorting, entry limit + hidden count, missing paths as states, a `path` to a file opens it in its directory), `ContainerFilesSettingsPortImplementor`.
- Docker adapter: `DockerContainerFilesPortImplementor` over the raw `DockerHttpClient` (`ContainerArchive`, `ArchiveStat`, `ArchiveDirectory`, `ArchiveFile`, `BudgetedStream`, `TailBuffer`); verified against Docker 29.9.3 on a never-started container (direct entries only, root, symlinked directory, budget runs out, tail/head, tail beyond budget → head, missing path). commons-compress and jackson-databind declared explicitly.
- File adapter `JsonContainerFilesSettingsRepositoryPortImplementor` (`container-files.json`).
- Web: `ContainerFilesController` (`/services/{id}/files?path=&file=&from-start=`), `ContainerFilesPage`, `FileSize`, `ContainerFilesLinks` (`containerFilesEnabled`), template `container-files.html` (split view), CSS; "Container files" fieldset on `/users` (`POST /users/container-files`); "Files" on the service page and in the dashboard card's details (admins, feature on, managed services); `AuthenticationFilter` admin-only for `/services/*/files`.
- Boot `ContainerFilesConfiguration`; `RunningMyai` registers `ContainerFilesPortMock`.
- docker-proxy `-allowGET` gains `archive`; READMEs (`server/app`, `adapter/out/docker`, `adapter/out/file`) updated.
- Not done here: the Download button (Build: download container files) and the "listed completely while the service runs" sentence (Build: list and tail through exec on running containers). Not checked by hand against a real LLM service container.
