# myai-testing-http-stub

A stub HTTP/1.1 server for tests, on `java.net.ServerSocket` only (no `com.sun.*`). `new StubHttpServer(handler)` listens on a free loopback port (`address()`); the `StubHandler` gets every `StubRequest` (method, target, lower-case headers, body) and returns a `StubResponse`: `Fixed` (with `Content-Length`) or `Chunked` (each chunk flushed, for streaming). Each connection is answered on a virtual thread and closed after the response; `requests()` lists what arrived. Used as `testImplementation(project(":myai-testing-http-stub"))`.
