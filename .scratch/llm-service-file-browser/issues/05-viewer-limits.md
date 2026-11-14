# What are the viewer's limits: tail size, text or binary, very large directories?

Type: grilling
Status: resolved
Blocked by:
Parent: [Container file browser](../map.md)

## Question

Given the page (03) and the listing strategy (04): how many KB the tail-first view shows (N), whether N is fixed or an admin setting like the budget; how the core tells a text file from a binary one (e.g. no NUL byte and valid UTF-8 in the first bytes read); and what the page does with a directory of very many entries (e.g. thousands of files: show all, or a limit with a note).

## Answer

Decided with the user, 2026-11-14:

- **Preview size:** admin setting "Show the last … KB of a text file" (16–4 096, default 256), the same size for "show from the start".
- **Text or binary:** the bytes read for the preview are text when they contain no NUL byte and decode as UTF-8, after dropping up to 3 bytes of a character cut at the start of a tail; file extensions are ignored.
- **Large directories:** admin setting "Show at most … entries of a directory" (100–100 000, default 1 000), in sort order (directories first, then by name), then "… and N more entries not shown."; the rest by typing a path into the URL; no paging.
- Both settings live in the "Container files" fieldset on `/users` and are validated by the domain type that holds the container-files settings, next to the read budget.
