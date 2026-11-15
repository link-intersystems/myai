package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import com.linkintersystems.myai.port.out.http.ServiceHttpPortMock;
import com.linkintersystems.myai.port.out.router.ForwardedRequest;
import com.linkintersystems.myai.port.out.router.ForwardingPortMock;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GenericPluginSemiIntegrationTest {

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
    void runsTheConfiguredContainerAndForwardsItsDeclaredWebInterface() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, new ServiceHttpPortMock(), forwarding)) {
            HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("generic"), "name", List.of("vLLM")));
            String location = created.headers().firstValue("Location").orElseThrow();
            String id = location.substring(location.indexOf("/services/") + "/services/".length());
            myai.post("/services/" + id, Map.of("service-name", List.of("vLLM"), "image", List.of("vllm/vllm-openai:v0.11.0"),
                    "environment", List.of("A=1"), "secret-environment", List.of("TOKEN=t-1"), "port", List.of("8000"),
                    "apis", List.of("openai"), "web-interfaces", List.of("docs | API docs | /docs")));

            assertThat(myai.get("/services/" + id).body()).contains("API docs").doesNotContain("t-1");
            myai.post("/services/" + id + "/start", Map.of());
            ContainerSpec spec = containers.specOf(containers.containerOf(new LlmServiceId(id)).orElseThrow());
            assertThat(spec.image()).isEqualTo("vllm/vllm-openai:v0.11.0");
            assertThat(spec.environment()).containsEntry("A", "1").containsEntry("TOKEN", "t-1");

            myai.get("/services/" + id + "/docs/index.html");
            assertThat(forwarding.forwarded()).extracting(ForwardedRequest::uri).containsExactly(URI.create("http://c1:8000/docs/index.html"));
        }
    }
}
