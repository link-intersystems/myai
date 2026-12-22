# How Ollama models can be listed, pulled and removed without the running service

Ticket: [02](../issues/02-ollama-offline-models.md). Researched 2026-12-22.

**Sources.** Ollama source at tag `v0.40.16` (commit `d63b702`), the version of both images the plugin uses (`ollama/ollama:0.40.16` and `:0.40.16-rocm`, `plugins/ollama/.../OllamaBackend.java`), from `https://github.com/ollama/ollama`; its `docs/api.md`, `docs/faq.mdx`, `Dockerfile`. Cited as `v0.40.16:<path>`. The myai plugin: `server/app/plugins/ollama/`.

Legend: **[V]** verified by reading the source/docs named; **[A]** assumption or inference, not run.

## 1. Reading installed models and sizes from the storage

**[V] Layout** under `OLLAMA_MODELS` (`/root/.ollama/models`, `ModelsStorage.TARGET`; `v0.40.16:envconfig/config.go` `Models()`, `manifest/paths.go`):

| Path | Content |
|---|---|
| `blobs/sha256-<64 hex>` | every layer (GGUF weights, template, params, license, ...), every config blob **and, since the manifests-v2 store, every manifest itself** |
| `blobs/sha256-<hex>-partial`, `...-partial-<N>` | an unfinished download and its per-part progress files |
| `manifests-v2/<host>/<namespace>/<model>/<tag>` | the named manifest: on Linux a **symlink** to `blobs/sha256-<manifest digest>` (copied file on Windows); host `ollama.com` for the public registry, `:` encoded as `%3A` (`linkManifest`, `v2NameFilepath`) |
| `manifests/<host>/<namespace>/<model>/<tag>` | the legacy tree (`registry.ollama.ai/library/...`), still written after each pull as a "downgrade anchor" so an older Ollama does not garbage-collect the new manifest blobs (`WriteLegacyAnchor`, `server/images.go` `writePullDowngradeAnchor`) |

- **[V]** A manifest is JSON `{schemaVersion, mediaType, config:{digest,size,mediaType}, layers:[{digest,size,mediaType,...}], runner?, format?}` or a **manifest list** (`mediaType application/vnd.ollama.manifest.list.v2+json`, `manifests:[...]`, children may be references `{mediaType, digest}` to manifest blobs) (`v0.40.16:manifest/manifest.go`).
- **[V]** Lookup order for a name: `manifests-v2` first, then the legacy tree (also trying `registry.ollama.ai` ↔ `ollama.com`) (`resolveManifestPath`). The listing (`listModels`, `server/model_list.go`) reads the store from disk on every `/api/tags` and hides the internal downgrade guard tag `llamacpp:<digest>`.
- **[V] Size per model**: `/api/tags` reports the sum of the layer and config sizes from the manifest (`Manifest.Size()`), per model, not de-duplicated across models. `manifest.TotalSizeForName` de-duplicates within one name (manifest lists) and excludes the manifest blobs.
- **[V/A] Without double counting**: a blob is shared when several manifests list the same digest (e.g. variants made with `/api/create` from the same GGUF, the plugin's quantized variants share nothing but small layers). Real disk use = the sum of the sizes of the **distinct** digests over all manifests; per model "exclusive" size = sizes of digests no other manifest references (that is what a delete would free, see §3). [A] This has to be computed by the reader; Ollama has no API for it.
- **[A] Recommendation:** do not re-implement the reader in the core. The format changed in 0.40 (v2 symlinks, manifest lists, references, legacy anchors) and may change again. Read through Ollama itself: `/api/tags` of the running service, or of an `ollama serve` in a task container while it is stopped (§2). A plain-file reader is possible (resolve symlinks into `blobs/`, parse JSON, union the digests) but must follow symlinks, which `GET /containers/{id}/archive` does (`adapter/out/docker/README.md`).
- **[V]** The plugin today reads installed models only through the running service (`OllamaApi`: `/api/tags`, `/api/ps`).

## 2. Pulling while the service is stopped (task container)

- **[V]** The CLI (`ollama pull`, `ollama list`, `ollama rm`) is only an HTTP client of a server (`api.ClientFromEnvironment()`, `v0.40.16:cmd/cmd.go`); there is no offline mode. The image is `ubuntu:24.04` with `ENTRYPOINT ["/bin/ollama"]`, `CMD ["serve"]`, `OLLAMA_HOST=0.0.0.0:11434`, no `curl` (`v0.40.16:Dockerfile` final stage); `sh` and `bash` are there (Ubuntu base).
- **[A]** A task container is therefore: same image and storage mount, no GPUs, entrypoint `sh -c 'ollama serve & until ollama list >/dev/null 2>&1; do sleep 1; done; ollama pull "$1"'`. `ollama serve` starts without a GPU (CPU only); nothing is loaded by a pull.
- **[V] Progress (`/api/pull` stream)**: NDJSON `{"status","digest","total","completed"}` (`api.ProgressResponse`): statuses `pulling manifest`, `pulling <12 hex>` with `total`/`completed` per blob (every 60 ms, `blobDownload.Wait`), `verifying sha256 digest`, `writing manifest`, `removing unused layers`, `success`; errors as `{"error": ...}` (`server/images.go` `PullModel`, `docs/api.md` "Pull a Model"). The plugin already parses this stream (`OllamaApi.pull`, `JobStatus`).
- **[V]** `ollama pull` renders progress bars with ANSI control sequences to **stderr**, whether or not it is a terminal (`pullModelWithProgress`, `progress.NewProgress(os.Stderr)`). [A] Parsing that from container logs is fragile.
- **[V] Surprise:** the core's task containers run with network `none` (`adapter/out/docker/.../TaskContainer.java`). A pull needs internet, and with `none` the core cannot reach the task's API either.
- **[A] Best option:** run the task container (the service image, `ollama serve`, the storage mount, no GPUs) **on the `myai-llm` network with an alias**, and let the core call `/api/pull`, `/api/tags`, `/api/delete` on it exactly as on the running service. One code path for running and stopped, progress from the same NDJSON stream, cancel by closing the request. Needs a task variant that is network-attached and long-lived (until the core stops it), not the log-following `runTask`.
- **[V] Cancel**: closing the `/api/pull` request cancels it: the handler's context is the request's (`PullHandler`), and a blob download is cancelled when its last waiter leaves (`blobDownload.release`). Concurrent pulls of the same blob in one process share one download (`blobDownloadManager` `sync.Map`; docs: "multiple calls will share the same download progress").
- **[V] Resume**: "Cancelled pulls are resumed from where they left off" (`docs/api.md`): the `-partial` file and its `-partial-<N>` part records stay and are read again by `blobDownload.Prepare`. Finished blobs are reused (cache hit).

## 3. Removing offline, garbage collection, `OLLAMA_NOPRUNE`

- **[V]** `DELETE /api/delete` (`ollama rm`) → `manifest.RemoveNamed`: collects the blobs the model's manifest references (including the manifest blob(s)), removes the v2 path and the legacy paths, then deletes those candidate blobs that no other manifest still references (`removeUnreferencedBlobs`, which computes the retained set over all named manifests). This happens on every delete, **independent of `OLLAMA_NOPRUNE`** (`server/routes.go` `DeleteHandler`, `manifest/manifest.go`).
- **[V]** `OLLAMA_NOPRUNE` only affects: the startup prune of `ollama serve` (`PruneLayers`: removes unreferenced blobs and invalid-named files such as stale `-partial` files, both only if older than `layerPruneGracePeriod = 1h`, plus empty manifest dirs and old split-model dirs), and removing the old layers after a pull/create replaced a tag (`server/routes.go` ~2489, `server/images.go`, `server/create.go`; `envconfig` "Do not prune model blobs on startup").
- **[A]** Offline removal = the same as online through an `ollama serve` task container (`/api/delete`). Deleting files by hand would have to replicate the retained-set computation over both manifest trees and manifest lists; not recommended.
- **[V]** The plugin already deletes through `/api/delete` (`OllamaApi`).

## 4. Two Ollama processes on the same storage

**[V]** All locking is in-process: `manifestStoreMu sync.Mutex` (manifest writes and garbage collection) and `blobDownloadManager sync.Map` (one download per digest) (`manifest/manifest.go`, `server/download.go`). Nothing locks the directory across processes. Writes are atomic per file (temp file + rename for blobs and manifests), so readers never see half a manifest.

**[A] Therefore not safe in general.** Concrete races (inferred from the code, not reproduced):

1. **Same blob, two pulls**: both processes write `sha256-<d>-partial` and its part files at once → corrupt partials; the SHA-256 check then fails and the blob is deleted (`verifyBlob`, `errDigestMismatch`), i.e. a failed pull, not silent corruption.
2. **Startup prune vs. a running pull**: the service starting while a task pulls runs `PruneLayers`; blobs the task finished more than 1 h ago but whose manifest is not yet written are unreferenced and get deleted (long multi-blob pulls); a paused `-partial` older than 1 h is deleted too (resume lost). `OLLAMA_NOPRUNE=1` on the service avoids this.
3. **Delete vs. pull**: a delete in one process computes the retained set without the other's not-yet-written manifest; a blob shared by the deleted model and the one being pulled can be removed.
4. **Reads are fine**: `/api/tags` reads the disk each time, so the running service sees a model the task finished, without restart.

Precedent in the repo: the quantize task writes a blob into `blobs/` while the service may run, then the service creates the manifest (`QuantizeTask`, under a temporary name `myai-quantize-*.partial`, which the 1 h prune would also delete if left behind).

**Consequence:** at most one Ollama process writes to a storage at a time: installs while running go through the service; while stopped, through one task server; the service must not start while a task server writes (hand over or block, ticket 05).
