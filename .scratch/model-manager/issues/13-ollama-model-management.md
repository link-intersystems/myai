# 13 Ollama ModelManagement

Status: ready-for-agent
Blocked by: 11

Spec: [../spec.md](../spec.md), "Plugins: Ollama"; [research](../research/02-ollama-offline-models.md)

## What

Implement `ModelManagement` in the Ollama plugin. Running: exec the CLI against the service's own server. Stopped: a script that starts `ollama serve &`, waits until it answers, then runs the command. Parse the list and pull progress. Check model names. Mark installed models in the install suggestions. Remove the panel's pull and delete controls; variants and quantize stay on the panel.

## Acceptance criteria

- [ ] First verify whether `ollama pull` without a TTY prints usable progress. If it doesn't, the command reads the `/api/pull` NDJSON. Record the finding in the module README.
- [ ] Sizes as `ollama list` shows them. No direct reading of manifests.
- [ ] Interrupted pulls are listed as incomplete and resume when installed again.
- [ ] Variants are listed and can be removed through the model manager.
- [ ] Plugin tests for commands, parsers and the name check.
