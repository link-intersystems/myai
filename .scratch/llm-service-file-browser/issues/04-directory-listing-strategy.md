# How does the browser list a directory: archive with a budget, exec, or both?

Type: grilling
Status: open
Blocked by: 01
Parent: [Container file browser](../map.md)

## Question

Listing a directory through the archive call costs its whole subtree (see the answer of 01). Which listing strategy does the core use:

- archive only, reading tar headers until a byte/time budget runs out and showing the listing as incomplete (works on stopped containers, never on huge directories);
- exec (`find -maxdepth 1 -printf …`, no shell) on running containers, archive with a budget as fallback (fast, but needs exec in the socket-proxy allow-list, which lets the app run any command in any container, and tools in the image);
- something else?

And which budget, and what the page says when a listing is incomplete.
