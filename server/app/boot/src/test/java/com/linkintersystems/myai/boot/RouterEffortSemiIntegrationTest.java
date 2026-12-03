package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import com.linkintersystems.myai.port.out.http.ServiceHttpPortMock;
import com.linkintersystems.myai.port.out.router.ForwardingPortMock;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RouterEffortSemiIntegrationTest {

    private static final String CHAT = "{\"model\":\"coding\",\"reasoning_effort\":\"medium\",\"messages\":[{\"role\":\"user\",\"content\":\"hi\"}]}";

    @TempDir
    private Path root;

    private final ForwardingPortMock forwarding = new ForwardingPortMock();

    @BeforeEach
    void bundleThePlugins() throws IOException {
        new BuiltPlugins().copyTo(root.resolve("bundled"));
        Files.createDirectories(root.resolve("proc"));
        forwarding.respond(200, Map.of("Content-Type", "application/json"), "{}");
    }

    @Test
    void theRoutesEffortAppliesUntilTheStrategySetsOneForEveryRoute() throws Exception {
        String strategy;
        String remote;
        try (RunningMyai myai = running()) {
            remote = addRemote(myai);
            strategy = myai.routingStrategy("model-based", "By model");
            myai.post(strategy, modelBased(remote, "NONE"));
            myai.post(strategy + "/activate", Map.of());

            chat(myai);
            assertThat(lastForwardedBody()).contains("\"reasoning_effort\":\"low\"");

            assertThat(myai.post(strategy, modelBased(remote, "HIGH")).statusCode()).isEqualTo(302);
        }

        try (RunningMyai myai = running()) {
            assertThat(myai.get(strategy).body()).contains("value=\"HIGH\" selected");

            chat(myai);
            assertThat(lastForwardedBody()).contains("\"reasoning_effort\":\"high\"");
        }
    }

    private Map<String, List<String>> modelBased(String service, String strategyEffort) {
        Map<String, List<String>> form = new HashMap<>(Map.of("strategy-name", List.of("By model"), "route-0-name", List.of("coding"),
                "route-0-service", List.of(service), "route-0-model", List.of("qwen3-coder:30b"), "route-0-effort", List.of("LOW")));
        form.put("strategy-effort", List.of(strategyEffort));
        return form;
    }

    private void chat(RunningMyai myai) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(myai.baseUrl() + "/router/v1/chat/completions"))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + myai.apiToken())
                    .POST(HttpRequest.BodyPublishers.ofString(CHAT))
                    .build();
            assertThat(client.send(request, HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(200);
        }
    }

    private String lastForwardedBody() {
        return new String(forwarding.forwarded().getLast().body(), StandardCharsets.UTF_8);
    }

    private String addRemote(RunningMyai myai) throws Exception {
        HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("openai-compatible"), "name", List.of("Remote")));
        String location = created.headers().firstValue("Location").orElseThrow();
        String service = location.substring(location.indexOf("/services/"));
        myai.post(service, Map.of("service-name", List.of("Remote"), "url", List.of("https://remote.example")));
        return service.substring("/services/".length());
    }

    private RunningMyai running() {
        return new RunningMyai(root, new ContainerRuntimePortMock(), new ServiceHttpPortMock(), forwarding);
    }
}
