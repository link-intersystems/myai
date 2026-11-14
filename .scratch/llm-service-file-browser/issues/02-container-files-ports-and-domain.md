# How do the ports and domain types for container files look?

Type: grilling
Status: open
Blocked by: 01, 04
Parent: [Container file browser](../map.md)

## Question

Given the Docker mechanism chosen in 01: which primary port(s) does the web adapter call (e.g. browse a directory, view a file, download a file), which secondary port reaches Docker (extend `ContainerRuntimePort` or a separate port), and which domain/port types carry paths, entries and file content (e.g. a strong path type that rejects relative paths), including how "no container", "not found" and "not readable" are reported?
