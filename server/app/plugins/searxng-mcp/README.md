# myai-plugins-searxng-mcp

Bundled plugin `searxng-mcp` with the managed LLM service type `searxng-mcp` ("SearXNG MCP"): the web-search MCP server from `server/mcp` (tool `search_web`) as a myai service. It serves no models and needs no LLM devices.

- Image: `myai-searxng-mcp:latest`, built on the server with `docker build -t myai-searxng-mcp:latest server/mcp` (it is in no registry; myai uses the local image).
- Settings: the image and the SearXNG address (default `http://searxng:8080`, a SearXNG service named "SearXNG").
- Web interface `mcp` ("MCP", exported by default): the MCP endpoint (streamable HTTP) at `/services/<id>/mcp/`. MCP clients authenticate with a myai user's API token (`Authorization: Bearer …` or `x-api-key`), which myai checks and does not forward. The container runs the endpoint at `/` (`MCP_HTTP_PATH`) without its own host check (`MCP_DNS_REBINDING_PROTECTION=false`), since myai forwards with the container's host name.
