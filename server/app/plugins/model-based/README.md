# myai-plugins-model-based

Bundled routing strategy `model-based`: routes `{name, LLM service, model}`; a request whose model equals a route's name goes to that service with the route's model (empty = the request's model), any other to the default route (none: 400). `/v1/models` lists the route names; other paths go unchanged to the default route's service. Routes to deleted services are shown as such.
