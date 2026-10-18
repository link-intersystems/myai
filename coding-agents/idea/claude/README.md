In IntelliJ IDEA use "add custom agent" to open the `acp.json`.

Here is a template that you can use with the myai server:

```json
{
  "default_mcp_settings": {},
  "agent_servers": {
    "MyAi - Claude": {
      "command": "npx",
      "args": [
        "--yes",
        "@agentclientprotocol/claude-agent-acp"
      ],
      "env": {
        "ANTHROPIC_BASE_URL": "https://ai.fritz.box/router",
        "ANTHROPIC_AUTH_TOKEN": "<YOUR_TOKEN>",
        "NODE_EXTRA_CA_CERTS": "<YOUR_USER_HOME>/.myai/server.pem",
//        "ANTHROPIC_MODEL": "qwen3-coder-next-128k:latest",
        "ANTHROPIC_DEFAULT_OPUS_MODEL": "qwen3-coder-next-128k:latest",
        "ANTHROPIC_DEFAULT_SONNET_MODEL": "qwen3.8:27b",
        "ANTHROPIC_DEFAULT_FABLE_MODEL": "deepseek-r1-70b-64k:latest",
        "ANTHROPIC_DEFAULT_HAIKU_MODEL": "gpt-oss:120b"
      }
    }
  }
}
```