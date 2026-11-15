import os

from mcp.server.fastmcp import FastMCP
from mcp.server.transport_security import TransportSecuritySettings
from web_agent import web_search

# Run as a myai LLM service, myai authenticates the clients and forwards with the container's own
# host name, so the plugin switches the host check off and serves the endpoint at /.
security = TransportSecuritySettings(
    enable_dns_rebinding_protection=os.getenv("MCP_DNS_REBINDING_PROTECTION", "true") != "false",
    allowed_hosts=[
        "ai.fritz.box",
        "ai.fritz.box:*",
        "127.0.0.1",
        "127.0.0.1:*",
        "localhost",
        "localhost:*",
    ],
)

mcp = FastMCP(
    "searxng",
    transport_security=security,
    streamable_http_path=os.getenv("MCP_HTTP_PATH", "/mcp"),
)

@mcp.tool()
def search_web(query: str, max_results: int = 5) -> str:
    """Search the public web using the local SearXNG server."""
    return web_search(query, max_results)

app = mcp.streamable_http_app()
