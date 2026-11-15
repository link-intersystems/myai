package com.linkintersystems.myai.adapter.http;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.plugin.api.ServiceUnavailableException;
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

    private URI closedPort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return URI.create("http://localhost:" + socket.getLocalPort() + "/v1/telemetry");
        }
    }
}
