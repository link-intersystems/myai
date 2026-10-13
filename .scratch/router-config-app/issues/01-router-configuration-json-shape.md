# Router configuration JSON shape

Type: grilling
Status: resolved

## Question

What exactly does the router configuration document look like as JSON: field names, how a route's name, criteria and model are nested, how the default route is marked, where the router model and classifier instruction sit, and whether it carries a version or change marker the router can use to detect changes? The same shape serves the packaged default, the REST endpoint and (unless ticket 10 decides otherwise) the stored file.

## Answer

One JSON document, the same for the packaged default, the REST endpoint and the stored file (unless ticket 10 decides otherwise for storage). Shown with today's values, criteria shortened:

```json
{
  "revision": 0,
  "routerModel": "tev1:4b",
  "classifierInstruction": "Choose the best model route for this software engineering request.",
  "defaultRoute": "coding",
  "routes": [
    { "name": "fast", "criteria": "Simple explanation, ...", "model": "qwen3.6-128k" },
    { "name": "coding", "criteria": "Normal software ...", "model": "qwen3-coder-next-128k" },
    { "name": "reasoning", "criteria": "Difficult root-cause ...", "model": "deepseek-r1-70b-64k" },
    { "name": "large_context", "criteria": "Task whose main ...", "model": "qwen3-coder-next-128k" }
  ]
}
```

- **Route table:** `routes` is an ordered array of objects with `name`, `criteria` and `model`, not an object keyed by name. Unique names are a validation rule.
- **Array order:** the display order and the order in which criteria are sent to the router model. It carries no priority or tie-break meaning.
- **Default route:** top-level `defaultRoute` holding a route name that must exist in `routes`. No per-route flag.
- **Router model and classifier instruction:** flat top-level `routerModel` and `classifierInstruction`.
- **Naming and types:** camelCase; every field is a string except the integer `revision`.
- **Change marker:** `revision`, incremented by the app on every save; the packaged default carries `0`. The router can report the revision it runs.
- **No format version field:** router and app ship from the same repo and are deployed together.
- **Not in the document:** the System One `keep_alive` (`30m`) and the routing-text limits (last 2000 / 12000 characters) stay hardcoded in `router.py`.

Left to other tickets: what the router does with an invalid or partial document (ticket 08), and limits on names, criteria and route count (ticket 03).
