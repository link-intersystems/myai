# myai-adapter-out-http

JDK `HttpClient` adapters: `ServiceHttpPort` (calls of plugins to their service: JSON requests, streamed lines) and `ForwardingPort` (the router's forwarding: method, headers and body to the service, status, headers and body streamed back chunk by chunk, hop-by-hop headers dropped).
