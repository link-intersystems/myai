# myai-plugins-open-webui

Bundled plugin `open-webui` with the managed LLM service type `open-webui`: the Open WebUI chat UI (`ghcr.io/open-webui/open-webui:main`) as a myai service. It serves no models itself (`apis()` is empty); it talks to the models through the myai router.

- Router (`RouterClient`): `OPENAI_API_BASE_URL` is the router (`myai.router-url` + `/v1`), `OPENAI_API_KEY` the service's own router token that myai creates, or a token set in the settings ("Router token", e.g. a user's API token).
- Its own login is off (`WEBUI_AUTH=False`): myai's login protects it. Ollama is off; WebSockets are off (the myai proxy forwards HTTP only, Open WebUI falls back to polling). `WEBUI_SECRET_KEY` is generated for a new service.
- Data (chats, users, settings): a host path or a volume per service at `/app/backend/data`. To keep the data of the former Compose service, set "Data host path" to its directory (default `/srv/ai/open-webui`).
- Web interface (`WebInterface`, on by default): `/` of the container, opened from the dashboard at `/services/<id>/web/`. Open WebUI only works at the root of a site, which myai no longer gives to web interfaces, so it does not work there; reach it another way (e.g. publish its port).
- Needs no LLM devices (`needsLlmDevices()` is `false`): its service page offers none.
