package com.linkintersystems.myai.adapter.registry;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

final class StubRegistry implements AutoCloseable {

    private static final String TOKEN = "t0k";

    private final List<String> requests = new CopyOnWriteArrayList<>();
    private final StubHttpServer server = new StubHttpServer(this::handle);

    StubRegistry() throws IOException {
    }

    URI address() {
        return server.address();
    }

    List<String> requests() {
        return List.copyOf(requests);
    }

    @Override
    public void close() throws IOException {
        server.close();
    }

    private StubResponse handle(StubRequest request) {
        requests.add(request.toString());
        return switch (request.path()) {
            case "/token" -> new StubResponse(200, "{\"token\":\"" + TOKEN + "\",\"expires_in\":300}");
            case "/v2/team/app/tags/list" -> authorized(request) ? tagList(request) : challenge();
            case "/v2/team/app/manifests/main" -> authorized(request) ? manifest() : challenge();
            case "/v2/namespaces/ollama/repositories/ollama/tags" -> hubTags(request);
            case "/v2/rate/limited/tags/list" -> new StubResponse(429, "{}").withHeader("Retry-After", "120");
            case "/v2/slow/app/tags/list" -> slowly(new StubResponse(200, "{\"tags\":[]}"));
            default -> new StubResponse(404, "{\"errors\":[]}");
        };
    }

    private StubResponse tagList(StubRequest request) {
        if (request.query().contains("last=")) {
            return new StubResponse(200, "{\"name\":\"team/app\",\"tags\":[\"main\"]}");
        }
        return new StubResponse(200, "{\"name\":\"team/app\",\"tags\":[\"1.0\",\"1.1\"]}")
                .withHeader("Link", "</v2/team/app/tags/list?n=1000&last=1.1>; rel=\"next\"");
    }

    private StubResponse manifest() {
        return new StubResponse(200, Map.of("Docker-Content-Digest", "sha256:abc123"), "");
    }

    private StubResponse hubTags(StubRequest request) {
        if (request.query().contains("page=2")) {
            return new StubResponse(200, "{\"next\":null,\"results\":[{\"name\":\"0.12.3-rocm\",\"tag_last_pushed\":null}]}");
        }
        String next = address() + "/v2/namespaces/ollama/repositories/ollama/tags?page=2&page_size=100";
        return new StubResponse(200, "{\"next\":\"" + next + "\",\"results\":[{\"name\":\"0.13.1-rocm\",\"tag_last_pushed\":\"2026-11-10T08:15:30.123456Z\"}]}");
    }

    private boolean authorized(StubRequest request) {
        return request.header("Authorization").filter(("Bearer " + TOKEN)::equals).isPresent();
    }

    private StubResponse challenge() {
        return new StubResponse(401, "{\"errors\":[]}").withHeader("WWW-Authenticate",
                "Bearer realm=\"" + address() + "/token\",service=\"stub\",scope=\"repository:team/app:pull\"");
    }

    private StubResponse slowly(StubResponse response) {
        try {
            Thread.sleep(1500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return response;
    }
}
