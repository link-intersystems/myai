# myai-plugins-generic

Bundled plugin `generic` with the managed LLM service type `generic` ("Generic container"): any Docker image, configured entirely on the service page, for software myai has no own type for (e.g. vLLM, a TGI server, a tool with a web UI).

Settings (one item per line in the text areas):

- Image (required; "Browse versions" beside it), entrypoint and command (one argument per line; empty: the image's).
- Environment: `NAME=value`. Secret environment: `NAME=value` sets a secret (stored with the service's secrets as `env:NAME`, never shown again), `NAME` alone keeps the stored value, a removed line deletes it. A name may not be both.
- Volumes: `name:/path` (named volume `myai-<service id>-<name>`, kept when the container is recreated), `:ro` for read only.
- LLM devices: the service page offers them; the device nodes of the assigned ones go into the container.
- Port: the container's API port (default 8080), where myai checks readiness and sends LLM API requests.
- LLM API: OpenAI- and/or Anthropic-compatible (`apis(config)`, API 1.9). With one, the router can route to it and its models are listed from `GET /v1/models` (`data[].id`); with none, the router does not translate for it and it lists no models.
- Web interfaces: `name | Title | /path | port` (port optional: the port above), returned by `webInterfaces(config)` (API 1.9) and exported by default; the core ignores names it reserves and repeated ones. Once the admin has chosen which web interfaces are exported, a newly declared one is unchecked until it is checked there.

A service can serve an LLM API, web interfaces, or both.
