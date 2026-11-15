package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import com.linkintersystems.myai.port.out.http.ServiceHttpPortMock;
import com.linkintersystems.myai.port.out.router.ForwardedRequest;
import com.linkintersystems.myai.port.out.router.ForwardingPortMock;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SearxngMcpSemiIntegrationTest {

    private static final String INITIALIZE = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\"}";

    @TempDir
    private Path root;

    private final ContainerRuntimePortMock containers = new ContainerRuntimePortMock();
    private final ForwardingPortMock forwarding = new ForwardingPortMock();

    @BeforeEach
    void thePlugins() throws IOException {
        new BuiltPlugins().copyTo(root.resolve("bundled"));
        Files.createDirectories(root.resolve("proc"));
    }

    @Test
    void letsAnMcpClientInWithAUsersApiTokenAndForwardsItWithoutTheToken() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, new ServiceHttpPortMock(), forwarding)) {
            HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("searxng-mcp"), "name", List.of("Search MCP")));
            String location = created.headers().firstValue("Location").orElseThrow();
            String service = location.substring(location.indexOf("/services/"));
            myai.post(service + "/start", Map.of());
            String token = myai.apiToken();

            assertThat(mcp(myai, service + "/mcp/", "Bearer " + token).statusCode()).isNotIn(302, 401, 403);
            assertThat(mcp(myai, service + "/mcp/", "Bearer wrong").statusCode()).isEqualTo(401);
            assertThat(mcp(myai, "/services", "Bearer " + token).statusCode()).as("only web interfaces take a token").isEqualTo(401);

            assertThat(forwarding.forwarded()).singleElement().satisfies(forwarded -> {
                assertThat(forwarded.uri()).isEqualTo(URI.create("http://c1:8000/"));
                assertThat(forwarded.headers()).doesNotContainKey("Authorization");
            });
        }
    }

    private HttpResponse<String> mcp(RunningMyai myai, String path, String authorization) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(HttpRequest.newBuilder(URI.create(myai.baseUrl() + path)).header("Authorization", authorization)
                    .header("Content-Type", "application/json").header("Accept", "application/json, text/event-stream")
                    .POST(HttpRequest.BodyPublishers.ofString(INITIALIZE)).build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
