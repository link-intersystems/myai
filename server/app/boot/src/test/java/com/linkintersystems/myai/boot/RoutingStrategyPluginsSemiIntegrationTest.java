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

class RoutingStrategyPluginsSemiIntegrationTest {

    private static final String MESSAGE = "{\"model\":\"coding\",\"messages\":[{\"role\":\"user\",\"content\":\"rename x\"}]}";

    @TempDir
    private Path root;

    private final ServiceHttpPortMock http = new ServiceHttpPortMock();
    private final ForwardingPortMock forwarding = new ForwardingPortMock();

    @BeforeEach
    void bundleThePlugins() throws IOException {
        new BuiltPlugins().copyTo(root.resolve("bundled"));
        Files.createDirectories(root.resolve("proc"));
    }

    @Test
    void offersAllThreeStrategiesWithTheirSettingsPages() throws Exception {
        try (RunningMyai myai = running()) {
            assertThat(myai.get("/routing").body()).contains("Passthrough").contains("Model-based").contains("Payload-based");

            assertThat(myai.get(myai.routingStrategy("passthrough", "Direct")).body()).contains("name=\"service\"");
            assertThat(myai.get(myai.routingStrategy("model-based", "By model")).body()).contains("name=\"route-0-name\"")
                    .contains("name=\"default-service\"");
            assertThat(myai.get(myai.routingStrategy("payload-based", "By content")).body()).contains("large_context")
                    .contains("Test without saving");
            assertThat(myai.get("/routing").body())
                    .contains("data-confirm=\"Do you really want to remove the routing strategy By content?\"");
        }
    }

    @Test
    void routesByTheRequestedModelOnceConfigured() throws Exception {
        try (RunningMyai myai = running()) {
            String remote = addRemote(myai, "https://gpu.example");
            String strategy = myai.routingStrategy("model-based", "By model");
            assertThat(myai.post(strategy, Map.of("strategy-name", List.of("By model"), "route-0-name", List.of("coding"),
                    "route-0-service", List.of(remote), "route-0-model", List.of("qwen3-coder:30b"))).statusCode()).isEqualTo(302);
            myai.post(strategy + "/activate", Map.of());

            send(myai, "POST", "/router/v1/messages", MESSAGE);

            assertThat(forwarding.forwarded().getFirst().uri()).hasToString("https://gpu.example/v1/chat/completions");
            assertThat(new String(forwarding.forwarded().getFirst().body(), StandardCharsets.UTF_8)).contains("\"model\":\"qwen3-coder:30b\"");
            assertThat(send(myai, "GET", "/router/v1/models", "").body()).contains("\"id\":\"coding\"");
        }
    }

    @Test
    void passthroughForwardsModelListsUnchanged() throws Exception {
        try (RunningMyai myai = running()) {
            String remote = addRemote(myai, "https://strata.example");
            assertThat(myai.get("/services").body())
                    .contains("data-confirm=\"Do you really want to remove the LLM service https://strata.example?\"");
            assertThat(myai.get("/myai-assets/confirm.js").body()).contains("window.confirm");
            String strategy = myai.routingStrategy("passthrough", "Direct");
            myai.post(strategy, Map.of("strategy-name", List.of("Direct"), "service", List.of(remote), "model", List.of("")));
            myai.post(strategy + "/activate", Map.of());

            send(myai, "GET", "/router/v1/models", "");

            assertThat(forwarding.forwarded().getFirst().uri()).hasToString("https://strata.example/v1/models");
        }
    }

    @Test
    void testsAPromptAgainstTheRouterModelWithoutSaving() throws Exception {
        try (RunningMyai myai = running()) {
            String classifier = addRemote(myai, "https://cpu.example");
            http.respond("POST", "https://cpu.example/v1/systemone", 200,
                    "{\"answers\":{\"route\":{\"choice\":\"fast\",\"probabilities\":{\"fast\":0.75,\"coding\":0.25},\"confidence\":0.75}}}");
            Map<String, List<String>> form = new HashMap<>(Map.of("classifier-service", List.of(classifier),
                    "classifier-model", List.of("tev1:4b"), "instructions", List.of("Choose."), "default-route", List.of("coding"),
                    "route-0-name", List.of("fast"), "route-0-criteria", List.of("simple"),
                    "route-1-name", List.of("coding"), "route-1-criteria", List.of("code")));
            form.put("test", List.of("on"));
            form.put("test-prompt", List.of("fix a typo"));

            String strategy = myai.routingStrategy("payload-based", "By content");
            form.put("strategy-name", List.of("By content"));

            String page = myai.post(strategy, form).body();

            assertThat(page).contains("Route: fast").contains("fast: 0.75").contains("confidence 0.75");
            assertThat(myai.get(strategy).body()).contains("large_context");
        }
    }

    private RunningMyai running() {
        return new RunningMyai(root, new ContainerRuntimePortMock(), http, forwarding);
    }

    private String addRemote(RunningMyai myai, String url) throws Exception {
        HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("openai-compatible"), "name", List.of(url)));
        String location = created.headers().firstValue("Location").orElseThrow();
        String service = location.substring(location.indexOf("/services/"));
        myai.post(service, Map.of("service-name", List.of(url), "url", List.of(url)));
        return service.substring("/services/".length());
    }

    private HttpResponse<String> send(RunningMyai myai, String method, String path, String body) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(myai.baseUrl() + path)).header("Content-Type", "application/json")
                    .header("x-api-key", myai.apiToken())
                    .method(method, body.isEmpty() ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body))
                    .build();
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }
}
