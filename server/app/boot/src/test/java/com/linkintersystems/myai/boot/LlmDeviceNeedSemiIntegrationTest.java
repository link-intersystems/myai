package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import com.linkintersystems.myai.port.out.http.ServiceHttpPortMock;
import com.linkintersystems.myai.port.out.router.ForwardingPortMock;
import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LlmDeviceNeedSemiIntegrationTest {

    private static final String DEVICES_LEGEND = "<legend>LLM devices</legend>";

    @TempDir
    private Path root;

    private final ContainerRuntimePortMock containers = new ContainerRuntimePortMock();

    @BeforeEach
    void thePlugins() throws IOException {
        new BuiltPlugins().copyTo(root.resolve("bundled"));
        Files.createDirectories(root.resolve("proc"));
    }

    @Test
    void offersLlmDevicesOnlyToServiceTypesThatNeedThem() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, new ServiceHttpPortMock(), new ForwardingPortMock())) {
            assertThat(myai.get(add(myai, "ollama-rocm", "Ollama")).body()).contains(DEVICES_LEGEND);
            assertThat(myai.get(add(myai, "searxng", "SearXNG")).body()).doesNotContain(DEVICES_LEGEND)
                    .contains("<legend>Web interfaces</legend>").contains("name=\"service-web-interfaces\" value=\"web\" checked");
            assertThat(myai.get(add(myai, "open-webui", "Chat")).body()).doesNotContain(DEVICES_LEGEND);
        }
    }

    @Test
    void startsAServiceThatNeedsNoDevicesWithoutAny() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, new ServiceHttpPortMock(), new ForwardingPortMock())) {
            String service = add(myai, "searxng", "SearXNG");
            myai.post(service + "/start", Map.of());

            String id = service.substring("/services/".length());
            assertThat(containers.specOf(containers.containerOf(new LlmServiceId(id)).orElseThrow()).deviceNodes()).isEmpty();
        }
    }

    private String add(RunningMyai myai, String type, String name) throws Exception {
        HttpResponse<String> created = myai.post("/services", Map.of("type", List.of(type), "name", List.of(name)));
        String location = created.headers().firstValue("Location").orElseThrow();
        return location.substring(location.indexOf("/services/"));
    }
}
