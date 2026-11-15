package com.linkintersystems.myai.adapter.http;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.port.out.router.ForwardedRequest;
import com.linkintersystems.myai.testing.httpstub.StubHttpServer;
import com.linkintersystems.myai.testing.httpstub.StubRequest;
import com.linkintersystems.myai.testing.httpstub.StubResponse;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class JdkForwardingPortImplementorIntegrationTest {

    private StubHttpServer upstream;

    @BeforeEach
    void startUpstream() throws IOException {
        upstream = new StubHttpServer(this::answer);
    }

    @AfterEach
    void stopUpstream() throws IOException {
        upstream.close();
    }

    @Test
    void forwardsMethodHeadersAndBodyAndStreamsStatusHeadersAndBodyBack() throws IOException {
        List<Integer> statuses = new ArrayList<>();
        List<Map<String, String>> headers = new ArrayList<>();
        ByteArrayOutputStream body = new ByteArrayOutputStream();

        new JdkForwardingPortImplementor().forward(new ForwardedRequest("POST", uri("/v1/messages"),
                Map.of("Authorization", "Bearer k", "Content-Type", "application/json"),
                "{\"model\":\"m\"}".getBytes(StandardCharsets.UTF_8)), (status, responseHeaders) -> {
                    statuses.add(status);
                    headers.add(responseHeaders);
                    return body;
                });

        assertThat(upstream.requests()).singleElement().satisfies(request -> {
            assertThat(request.method()).isEqualTo("POST");
            assertThat(request.header("Authorization")).contains("Bearer k");
            assertThat(request.bodyText()).isEqualTo("{\"model\":\"m\"}");
        });
        assertThat(statuses).containsExactly(200);
        assertThat(headers.getFirst()).containsEntry("content-type", "text/event-stream").doesNotContainKey("transfer-encoding");
        assertThat(body.toString(StandardCharsets.UTF_8)).isEqualTo("event: one\n\nevent: two\n\n");
    }

    @Test
    void passesErrorStatusesOfTheServiceOn() throws IOException {
        List<Integer> statuses = new ArrayList<>();

        new JdkForwardingPortImplementor().forward(new ForwardedRequest("GET", uri("/missing"), Map.of(), new byte[0]),
                (status, responseHeaders) -> {
                    statuses.add(status);
                    return new ByteArrayOutputStream();
                });

        assertThat(statuses).containsExactly(404);
    }

    private StubResponse answer(StubRequest request) {
        if (request.path().equals("/v1/messages")) {
            return new StubResponse.Chunked(200, Map.of("Content-Type", "text/event-stream"), List.of("event: one\n\n", "event: two\n\n"));
        }
        return new StubResponse.Fixed(404);
    }

    private URI uri(String path) {
        return upstream.address().resolve(path);
    }
}
