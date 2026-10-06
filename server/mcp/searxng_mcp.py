from mcp.server.fastmcp import FastMCP
from mcp.server.transport_security import TransportSecuritySettings
from web_agent import web_search

security = TransportSecuritySettings(
    allowed_hosts=[
        "ai.fritz.box",
        "ai.fritz.box:*",
        "127.0.0.1",
        "127.0.0.1:*",
        "localhost",
        "localhost:*",
    ]
)

mcp = FastMCP(
    "searxng",
    transport_security=security,
)

@mcp.tool()
def search_web(query: str, max_results: int = 5) -> str:
    """Search the public web using the local SearXNG server."""
    return web_search(query, max_results)

app = mcp.streamable_http_app()
