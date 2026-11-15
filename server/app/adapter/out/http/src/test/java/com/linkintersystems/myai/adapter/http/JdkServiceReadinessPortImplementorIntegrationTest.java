package com.linkintersystems.myai.adapter.http;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.testing.httpstub.StubHttpServer;
import com.linkintersystems.myai.testing.httpstub.StubResponse;
import java.io.IOException;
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
        try (StubHttpServer server = new StubHttpServer(request -> new StubResponse.Fixed(status))) {
            return readiness.answers(server.address());
        }
    }
}
