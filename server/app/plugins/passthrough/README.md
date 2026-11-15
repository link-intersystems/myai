# myai-plugins-passthrough

Bundled routing strategy `passthrough`: every request, on any path (including `/v1/models`), goes unchanged to one LLM service, optionally with its model replaced (empty = the client's model). Replaces the old router's bypass and disabled modes.
