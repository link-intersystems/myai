package com.linkintersystems.myai.adapter.http;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.plugin.api.HttpResult;
import com.linkintersystems.myai.plugin.api.ServiceUnavailableException;
import com.linkintersystems.myai.testing.httpstub.StubHttpServer;
import com.linkintersystems.myai.testing.httpstub.StubResponse;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class JdkServiceHttpPortImplementorIntegrationTest {

    private final JdkServiceHttpPortImplementor http = new JdkServiceHttpPortImplementor(Duration.ofSeconds(5));

    @Test
    void namesARefusedConnectionAsAServiceNotListeningYet() throws IOException {
        URI closed = closedPort();

        assertThatThrownBy(() -> http.send("GET", closed, Map.of(), Optional.empty()))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessage("Cannot reach " + closed + ": connection refused, the service is not listening yet");
    }

    @Test
    void answersTheLineTheStreamWasStoppedAt() throws IOException {
        try (StubHttpServer server = new StubHttpServer(request -> new StubResponse.Fixed(400, Map.of(),
                "{\"status\":\"loading\"}\n{\"error\":\"no such model\"}\n{\"status\":\"ignored\"}\n"))) {
            HttpResult result = http.stream(server.address().resolve("/api/generate"), Map.of(), "{}",
                    line -> !line.contains("error"));

            assertThat(result.status()).isEqualTo(400);
            assertThat(result.body()).isEqualTo("{\"error\":\"no such model\"}");
        }
    }

    private URI closedPort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return URI.create("http://localhost:" + socket.getLocalPort() + "/v1/telemetry");
        }
    }
}
