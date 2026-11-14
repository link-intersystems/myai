# What are the viewer's limits: tail size, text or binary, very large directories?

Type: grilling
Status: open
Blocked by:
Parent: [Container file browser](../map.md)

## Question

Given the page (03) and the listing strategy (04): how many KB the tail-first view shows (N), whether N is fixed or an admin setting like the budget; how the core tells a text file from a binary one (e.g. no NUL byte and valid UTF-8 in the first bytes read); and what the page does with a directory of very many entries (e.g. thousands of files: show all, or a limit with a note).
