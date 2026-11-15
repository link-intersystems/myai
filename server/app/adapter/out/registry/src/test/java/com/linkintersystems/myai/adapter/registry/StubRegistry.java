package com.linkintersystems.myai.adapter.registry;

import com.linkintersystems.myai.testing.httpstub.StubHttpServer;
import com.linkintersystems.myai.testing.httpstub.StubRequest;
import com.linkintersystems.myai.testing.httpstub.StubResponse;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

final class StubRegistry implements AutoCloseable {

    static final String USER = "octocat";
    static final String SECRET = "s3cret";

    private static final String TOKEN = "t0k";
    private static final String USER_TOKEN = "us3r-t0k";
    private static final String HUB_TOKEN = "hub-t0k";
    private static final String BASIC = "Basic " + Base64.getEncoder().encodeToString((USER + ":" + SECRET).getBytes(StandardCharsets.UTF_8));

    private final StubHttpServer server = new StubHttpServer(this::handle);

    StubRegistry() throws IOException {
    }

    URI address() {
        return server.address();
    }

    List<String> requests() {
        return server.requests().stream().map(StubRequest::toString).toList();
    }

    @Override
    public void close() throws IOException {
        server.close();
    }

    private StubResponse handle(StubRequest request) {
        return switch (request.path()) {
            case "/token" -> token(request);
            case "/v2/team/private/tags/list" -> hasAuthorization(request, "Bearer " + USER_TOKEN) ? json(200, "{\"tags\":[\"secret-1\"]}")
                    : privateChallenge();
            case "/v2/basic/app/tags/list" -> hasAuthorization(request, BASIC) ? json(200, "{\"tags\":[\"basic-1\"]}")
                    : json(401, "{}").withHeader("WWW-Authenticate", "Basic realm=\"stub\"");
            case "/v2/auth/token" -> hubToken(request);
            case "/v2/namespaces/team/repositories/private/tags" -> hasAuthorization(request, "Bearer " + HUB_TOKEN)
                    ? json(200, "{\"next\":null,\"results\":[{\"name\":\"hub-secret-1\",\"tag_last_pushed\":null}]}")
                    : json(403, "{\"message\":\"permission denied\"}");
            case "/v2/team/app/tags/list" -> authorized(request) ? tagList(request) : challenge();
            case "/v2/team/app/manifests/main" -> authorized(request) ? manifest() : challenge();
            case "/v2/namespaces/ollama/repositories/ollama/tags" -> hubTags(request);
            case "/v2/rate/limited/tags/list" -> json(429, "{}").withHeader("Retry-After", "120");
            case "/v2/slow/app/tags/list" -> slowly(json(200, "{\"tags\":[]}"));
            default -> json(404, "{\"errors\":[]}");
        };
    }

    private StubResponse token(StubRequest request) {
        if (request.header("Authorization").isEmpty()) {
            return json(200, "{\"token\":\"" + TOKEN + "\",\"expires_in\":300}");
        }
        return hasAuthorization(request, BASIC) ? json(200, "{\"access_token\":\"" + USER_TOKEN + "\"}") : json(401, "{}");
    }

    private StubResponse hubToken(StubRequest request) {
        boolean valid = request.method().equals("POST") && request.bodyText().contains("\"identifier\":\"" + USER + "\"")
                && request.bodyText().contains("\"secret\":\"" + SECRET + "\"");
        return valid ? json(200, "{\"access_token\":\"" + HUB_TOKEN + "\"}") : json(401, "{}");
    }

    private StubResponse privateChallenge() {
        return json(401, "{\"errors\":[]}").withHeader("WWW-Authenticate",
                "Bearer realm=\"" + address() + "/token\",service=\"stub\",scope=\"repository:team/private:pull\"");
    }

    private boolean hasAuthorization(StubRequest request, String authorization) {
        return request.header("Authorization").filter(authorization::equals).isPresent();
    }

    private StubResponse tagList(StubRequest request) {
        if (request.query().contains("last=")) {
            return json(200, "{\"name\":\"team/app\",\"tags\":[\"main\"]}");
        }
        return json(200, "{\"name\":\"team/app\",\"tags\":[\"1.0\",\"1.1\"]}")
                .withHeader("Link", "</v2/team/app/tags/list?n=1000&last=1.1>; rel=\"next\"");
    }

    private StubResponse manifest() {
        return new StubResponse.Fixed(200, Map.of("Docker-Content-Digest", "sha256:abc123"), "");
    }

    private StubResponse hubTags(StubRequest request) {
        if (request.query().contains("page=2")) {
            return json(200, "{\"next\":null,\"results\":[{\"name\":\"0.12.3-rocm\",\"tag_last_pushed\":null}]}");
        }
        String next = address() + "/v2/namespaces/ollama/repositories/ollama/tags?page=2&page_size=100";
        return json(200, "{\"next\":\"" + next + "\",\"results\":[{\"name\":\"0.13.1-rocm\",\"tag_last_pushed\":\"2026-11-10T08:15:30.123456Z\"}]}");
    }

    private boolean authorized(StubRequest request) {
        return request.header("Authorization").filter(("Bearer " + TOKEN)::equals).isPresent();
    }

    private StubResponse challenge() {
        return json(401, "{\"errors\":[]}").withHeader("WWW-Authenticate",
                "Bearer realm=\"" + address() + "/token\",service=\"stub\",scope=\"repository:team/app:pull\"");
    }

    private StubResponse json(int status, String body) {
        return new StubResponse.Fixed(status, Map.of("Content-Type", "application/json"), body);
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
