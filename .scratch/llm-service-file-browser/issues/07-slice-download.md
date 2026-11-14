# Build: download container files

Type: task
Status: open
Blocked by: 06
Parent: [Container file browser](../map.md)

## Question

`DownloadContainerFilePort` and `ContainerFilesPort.download` (archive, streamed in constant memory, no budget, `Content-Disposition` with the file name, `Content-Length` from the stat), the Download button in the preview, 404 when the feature is off. Done when `./gradlew build` passes, including a test that a large file streams without being held in memory.
