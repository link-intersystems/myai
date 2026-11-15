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
import java.util.Objects;

final class StubLoginRegistry implements AutoCloseable {

    static final String USER = "octocat";
    static final String SECRET = "s3cret";

    private static final String TOKEN = "t0k";
    private static final String BASIC = "Basic " + Base64.getEncoder().encodeToString((USER + ":" + SECRET).getBytes(StandardCharsets.UTF_8));

    enum Kind { BEARER, BASIC, OPEN, BROKEN }

    private final Kind kind;
    private final StubHttpServer server = new StubHttpServer(this::handle);

    StubLoginRegistry(Kind kind) throws IOException {
        this.kind = Objects.requireNonNull(kind, "kind");
    }

    URI address() {
        return server.address();
    }

    List<StubRequest> requests() {
        return server.requests();
    }

    @Override
    public void close() throws IOException {
        server.close();
    }

    private StubResponse handle(StubRequest request) {
        return switch (request.path()) {
            case "/v2/" -> base(request);
            case "/token" -> request.header("Authorization").filter(BASIC::equals).isPresent()
                    ? json(200, "{\"token\":\"" + TOKEN + "\"}") : json(401, "{\"details\":\"incorrect username or password\"}");
            case "/v2/auth/token" -> hubToken(request);
            default -> json(404, "{}");
        };
    }

    private StubResponse base(StubRequest request) {
        return switch (kind) {
            case OPEN -> json(200, "{}");
            case BROKEN -> json(500, "{}");
            case BASIC -> hasHeader(request, BASIC) ? json(200, "{}")
                    : json(401, "{}").withHeader("WWW-Authenticate", "Basic realm=\"stub\"");
            case BEARER -> hasHeader(request, "Bearer " + TOKEN) ? json(200, "{}")
                    : json(401, "{}").withHeader("WWW-Authenticate", "Bearer realm=\"" + address() + "/token\",service=\"stub\"");
        };
    }

    private StubResponse hubToken(StubRequest request) {
        boolean valid = request.method().equals("POST") && request.bodyText().contains("\"identifier\":\"" + USER + "\"")
                && request.bodyText().contains("\"secret\":\"" + SECRET + "\"");
        return valid ? json(200, "{\"access_token\":\"hub\"}") : json(401, "{\"message\":\"unauthorized\"}");
    }

    private boolean hasHeader(StubRequest request, String authorization) {
        return request.header("Authorization").filter(authorization::equals).isPresent();
    }

    private StubResponse json(int status, String body) {
        return new StubResponse.Fixed(status, Map.of("Content-Type", "application/json"), body);
    }
}
