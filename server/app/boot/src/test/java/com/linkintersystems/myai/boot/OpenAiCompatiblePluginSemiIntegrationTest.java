package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import com.linkintersystems.myai.port.out.http.ServiceHttpPortMock;
import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OpenAiCompatiblePluginSemiIntegrationTest {

    @TempDir
    private Path root;

    private final ServiceHttpPortMock http = new ServiceHttpPortMock();

    @BeforeEach
    void bundleThePlugins() throws IOException {
        new BuiltPlugins().copyTo(root.resolve("bundled"));
        Files.createDirectories(root.resolve("proc"));
    }

    @Test
    void listsTheModelsOfAnExternalServiceWithItsTokenAndOffersNoLifecycle() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, new ContainerRuntimePortMock(), http)) {
            String service = add(myai);
            assertThat(myai.post(service, Map.of("service-name", List.of("Remote"),
                    "url", List.of("https://ai.fritz.box/strata/"), "token", List.of("t0ken"))).statusCode()).isEqualTo(302);
            http.respond("GET", "https://ai.fritz.box/strata/v1/models", 200, "{\"data\":[{\"id\":\"qwen3.8-flash-next\"}]}");

            String page = myai.get(service).body();

            assertThat(page).contains("qwen3.8-flash-next").contains("https://ai.fritz.box/strata")
                    .doesNotContain("<legend>LLM devices</legend>").doesNotContain(">Start<").doesNotContain("t0ken");
            assertThat(http.headers()).contains(Map.of("Authorization", "Bearer t0ken"));
            assertThat(myai.get("/services").body()).contains("not run by myai");
        }
    }

    @Test
    void showsWhenTheExternalServiceIsNotReachable() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, new ContainerRuntimePortMock(), http)) {
            String service = add(myai);

            assertThat(myai.get(service).body()).contains("Not reachable");
        }
    }

    private String add(RunningMyai myai) throws Exception {
        HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("openai-compatible"), "name", List.of("Remote")));
        String location = created.headers().firstValue("Location").orElseThrow();
        return location.substring(location.indexOf("/services/"));
    }
}
