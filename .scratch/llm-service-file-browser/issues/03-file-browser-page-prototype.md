# How do the file browser page and the file viewer look?

Type: prototype
Status: resolved
Blocked by:
Parent: [Container file browser](../map.md)

## Question

A rough HTML/CSS prototype in myai's style (`adapter/in/web/src/main/resources/static/myai-assets/myai.css`) of the directory page (breadcrumbs, entries with name, size, modified, type, working-directory shortcut, "no container") and of the file viewer (tail-first text, "show from the start", download): which layout, columns and controls does the user want?

## Comments

- Prototype: [file-browser-prototype.html](../prototype/file-browser-prototype.html), published at https://claude.ai/artifact/NHy6BvDc4pQqjKEBMZinKy. Variants A separate pages, B split view, C column browser; the bar also switches running / stopped / no container. Waiting for the user to choose.

## Answer

Variant **B, split view** (user, 2026-11-14), as in the [prototype](../prototype/file-browser-prototype.html) (https://claude.ai/artifact/NHy6BvDc4pQqjKEBMZinKy):

- One page `/services/{id}/files?path=…`: service head (name, type, online/offline badge; a note when stopped that the files are as the container left them), breadcrumbs (monospace, each segment a link), shortcuts "working directory (<path>)" and "root".
- Left: compact directory list, columns name and size; directories first, then files, by name; `..` row to the parent; symlinks show `→ target` and open their target; directories end in `/`.
- Right: preview of the selected file (sticky): name, size, modified, Download button; text tail-first with "Showing the last N KB of <size>. Show from the start" (and back); binary: "Binary file, not shown" plus download; unreadable: "Permission denied"; empty file: "Empty file."; nothing selected: "Select a file to view it here."
- No container: a note with a Start button instead of the list.
- Below 760 px the preview stacks under the list.
- Selecting a file keeps the directory in view, so the selected file must be part of the URL (e.g. `?path=<dir>&file=<name>`), so reloads and links keep it.
