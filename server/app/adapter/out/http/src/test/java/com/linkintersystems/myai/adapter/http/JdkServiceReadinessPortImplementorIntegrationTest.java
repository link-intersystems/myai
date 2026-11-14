package com.linkintersystems.myai.adapter.http;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class JdkServiceReadinessPortImplementorIntegrationTest {

    private final JdkServiceReadinessPortImplementor readiness = new JdkServiceReadinessPortImplementor(Duration.ofSeconds(1));

    @Test
    void aServiceAnswersWithAnyStatusBelowAServerError() throws IOException {
        assertThat(answersWith(404)).isTrue();
        assertThat(answersWith(200)).isTrue();
        assertThat(answersWith(503)).isFalse();
    }

    @Test
    void aServiceThatIsNotListeningDoesNotAnswer() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            URI closed = URI.create("http://localhost:" + socket.getLocalPort());
            socket.close();

            assertThat(readiness.answers(closed)).isFalse();
        }
    }

    private boolean answersWith(int status) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            exchange.sendResponseHeaders(status, -1);
            exchange.close();
        });
        server.start();
        try {
            return readiness.answers(URI.create("http://localhost:" + server.getAddress().getPort()));
        } finally {
            server.stop(0);
        }
    }
}
