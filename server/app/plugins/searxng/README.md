# myai-plugins-searxng

Bundled plugin `searxng` with the managed LLM service type `searxng`: the SearXNG metasearch engine (`docker.io/searxng/searxng:latest`) as a myai service. It serves no models (`apis()` is empty) and uses no router.

- Settings: unless "Settings host path" is set, the container writes myai's `settings.yml` (SearXNG defaults, image proxy, `json` results for the MCP tool) to `/tmp/searxng-settings.yml` (`SEARXNG_SETTINGS_PATH`) before it starts SearXNG. With a host path, that directory is mounted at `/etc/searxng` and its `settings.yml` is used. Either way `SEARXNG_SECRET`, generated for a new service, is the secret key.
- No valkey: the limiter is off (SearXNG's default).
- Cache: a volume per service at `/var/cache/searxng`.
- Reached by other containers on `myai-llm` by its host name: a service named "SearXNG" is `http://searxng:8080`, which a SearXNG MCP service (`plugins/searxng-mcp`) uses by default.
- Web interface `web` ("Web UI", exported by default): `/` of the container at `/services/<id>/web/`, with the top bar at `?embed=true`; chosen on the service page.
- Needs no LLM devices (`needsLlmDevices()` is `false`): its service page offers none.
