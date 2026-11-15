package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.service.LlmServiceId;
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

class OpenWebUiSemiIntegrationTest {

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
    void startsOpenWebUiWithTheRouterAndItsOwnTokenAndForwardsItsWebInterfaceBelowItsPath() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, new ServiceHttpPortMock(), forwarding)) {
            HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("open-webui"), "name", List.of("Chat")));
            String location = created.headers().firstValue("Location").orElseThrow();
            String id = location.substring(location.indexOf("/services/") + "/services/".length());
            myai.post("/services/" + id + "/start", Map.of());

            Map<String, String> environment = containers.specOf(containers.containerOf(new LlmServiceId(id)).orElseThrow()).environment();
            assertThat(environment).containsEntry("OPENAI_API_BASE_URL", "http://myai:8080/router/v1");
            assertThat(router(myai, environment.get("OPENAI_API_KEY")).statusCode()).isNotEqualTo(401);
            assertThat(myai.get("/").body()).contains("href=\"" + id + "/web/?embed=true\"").contains("title=\"Open Web UI\"");

            myai.get("/services/" + id + "/web/c/123?q=1");
            assertThat(myai.get("/_app/version.json").statusCode()).as("no web interface at the root").isEqualTo(404);
            assertThat(myai.get("/").body()).as("the root stays myai's").contains("LLM services");

            assertThat(forwarding.forwarded()).extracting(ForwardedRequest::uri).containsExactly(URI.create("http://c1:8080/c/123?q=1"));
        }
    }

    private HttpResponse<String> router(RunningMyai myai, String token) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(HttpRequest.newBuilder(URI.create(myai.baseUrl() + "/router/v1/models"))
                    .header("Authorization", "Bearer " + token).GET().build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
