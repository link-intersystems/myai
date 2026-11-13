# myai-plugins-openai-compatible

Bundled plugin `openai-compatible` with the external LLM service type `openai-compatible`: a service that runs elsewhere (another machine, a cloud API) and speaks the OpenAI API. It has a URL (`http(s)://host[:port][/path]`, requests go to the URL plus `/v1/…`) and an optional token (secret, sent as `Authorization: Bearer`), no lifecycle and no LLM devices. Its available models are those of `/v1/models`, which the panel lists.

Not yet: trusting a custom CA or self-signed certificate (the old app's `ssl-bundle`); the JDK's default trust store is used.
