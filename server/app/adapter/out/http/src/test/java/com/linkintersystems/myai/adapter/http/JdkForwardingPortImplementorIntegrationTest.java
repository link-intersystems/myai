package com.linkintersystems.myai.adapter.http;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.port.out.router.ForwardedRequest;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class JdkForwardingPortImplementorIntegrationTest {

    private final List<String> received = new CopyOnWriteArrayList<>();
    private HttpServer upstream;

    @BeforeEach
    void startUpstream() throws IOException {
        upstream = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        upstream.createContext("/v1/messages", exchange -> {
            received.add(exchange.getRequestMethod() + " " + exchange.getRequestHeaders().getFirst("Authorization") + " "
                    + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
            exchange.sendResponseHeaders(200, 0);
            try (OutputStream out = exchange.getResponseBody()) {
                for (String event : List.of("event: one\n\n", "event: two\n\n")) {
                    out.write(event.getBytes(StandardCharsets.UTF_8));
                    out.flush();
                }
            }
        });
        upstream.createContext("/missing", exchange -> {
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
        });
        upstream.start();
    }

    @AfterEach
    void stopUpstream() {
        upstream.stop(0);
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

        assertThat(received).containsExactly("POST Bearer k {\"model\":\"m\"}");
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

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + upstream.getAddress().getPort() + path);
    }
}
