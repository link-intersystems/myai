package com.linkintersystems.myai.testing.httpstub;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StubHttpServerIntegrationTest {

    @Test
    void answersWithTheHandlersResponseAndRecordsTheRequest() throws Exception {
        try (StubHttpServer server = new StubHttpServer(request -> new StubResponse.Fixed(201, Map.of("X-Seen", request.header("X-In").orElse("")),
                request.bodyText().toUpperCase()))) {
            HttpResponse<String> response = send(HttpRequest.newBuilder(server.address().resolve("/echo?q=1")).header("X-In", "in")
                    .POST(HttpRequest.BodyPublishers.ofString("hello")).build());

            assertThat(response.statusCode()).isEqualTo(201);
            assertThat(response.headers().firstValue("X-Seen")).contains("in");
            assertThat(response.body()).isEqualTo("HELLO");
            assertThat(server.requests()).singleElement().satisfies(request -> {
                assertThat(request).hasToString("POST /echo?q=1");
                assertThat(request.path()).isEqualTo("/echo");
                assertThat(request.query()).isEqualTo("q=1");
            });
        }
    }

    @Test
    void streamsAChunkedBody() throws Exception {
        try (StubHttpServer server = new StubHttpServer(request -> new StubResponse.Chunked(200, Map.of(), List.of("one ", "two")))) {
            HttpResponse<String> response = send(HttpRequest.newBuilder(server.address()).GET().build());

            assertThat(response.body()).isEqualTo("one two");
            assertThat(response.headers().firstValue("Transfer-Encoding")).contains("chunked");
        }
    }

    @Test
    void sendsNoBodyForHead() throws Exception {
        try (StubHttpServer server = new StubHttpServer(request -> new StubResponse.Fixed(200, Map.of(), "body"))) {
            HttpResponse<String> response = send(HttpRequest.newBuilder(server.address())
                    .method("HEAD", HttpRequest.BodyPublishers.noBody()).build());

            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.body()).isEmpty();
        }
    }

    private HttpResponse<String> send(HttpRequest request) throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }
}
