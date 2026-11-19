package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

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

class RouterApiModeSemiIntegrationTest {

    private static final String OPENAI_SELECTED = "value=\"OPENAI\" selected";
    private static final String ANTHROPIC_SELECTED = "value=\"ANTHROPIC\" selected";

    @TempDir
    private Path root;

    @BeforeEach
    void bundleThePlugins() throws IOException {
        new BuiltPlugins().copyTo(root.resolve("bundled"));
        Files.createDirectories(root.resolve("proc"));
    }

    @Test
    void eachRoutingStrategyKeepsItsOwnRouterApiModeAcrossARestart() throws Exception {
        String anthropic;
        String openAi;
        try (RunningMyai myai = new RunningMyai(root)) {
            String remote = addRemote(myai);
            anthropic = myai.routingStrategy("passthrough", "For Claude");
            openAi = myai.routingStrategy("passthrough", "For Open WebUI");
            assertThat(myai.get(anthropic).body()).contains(OPENAI_SELECTED);

            assertThat(myai.post(anthropic, Map.of("strategy-name", List.of("For Claude"), "strategy-api-mode", List.of("ANTHROPIC"),
                    "service", List.of(remote), "model", List.of(""))).statusCode()).isEqualTo(302);
        }

        try (RunningMyai myai = new RunningMyai(root)) {
            assertThat(myai.get(anthropic).body()).contains(ANTHROPIC_SELECTED);
            assertThat(myai.get(openAi).body()).contains(OPENAI_SELECTED);
        }
    }

    @Test
    void aFormWithoutTheRouterApiModeKeepsTheStrategysMode() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            String remote = addRemote(myai);
            String strategy = myai.routingStrategy("passthrough", "Direct");
            myai.post(strategy, form("ANTHROPIC", remote));

            assertThat(myai.post(strategy, Map.of("strategy-name", List.of("Direct"), "service", List.of(remote), "model", List.of("")))
                    .statusCode()).isEqualTo(302);

            assertThat(myai.get(strategy).body()).contains(ANTHROPIC_SELECTED);
        }
    }

    @Test
    void theModelListAnswersInTheModeOfTheActiveStrategyOnceSaved() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            String remote = addRemote(myai);
            String strategy = myai.routingStrategy("model-based", "By model");
            myai.post(strategy, modelBased("OPENAI", remote));
            myai.post(strategy + "/activate", Map.of());
            assertThat(models(myai)).contains("\"object\":\"list\"").contains("\"id\":\"coding\"");

            myai.post(strategy, modelBased("ANTHROPIC", remote));

            assertThat(models(myai)).contains("\"type\":\"model\",\"id\":\"coding\"").contains("\"has_more\":false")
                    .doesNotContain("\"object\"");
        }
    }

    private Map<String, List<String>> modelBased(String apiMode, String service) {
        return Map.of("strategy-name", List.of("By model"), "strategy-api-mode", List.of(apiMode), "route-0-name", List.of("coding"),
                "route-0-service", List.of(service), "route-0-model", List.of("qwen3-coder:30b"));
    }

    private String models(RunningMyai myai) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(myai.baseUrl() + "/router/v1/models"))
                    .header("x-api-key", myai.apiToken()).GET().build();
            return client.send(request, HttpResponse.BodyHandlers.ofString()).body();
        }
    }

    private Map<String, List<String>> form(String apiMode, String service) {
        return Map.of("strategy-name", List.of("Direct"), "strategy-api-mode", List.of(apiMode), "service", List.of(service),
                "model", List.of(""));
    }

    private String addRemote(RunningMyai myai) throws Exception {
        HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("openai-compatible"), "name", List.of("Remote")));
        String location = created.headers().firstValue("Location").orElseThrow();
        String service = location.substring(location.indexOf("/services/"));
        myai.post(service, Map.of("service-name", List.of("Remote"), "url", List.of("https://remote.example")));
        return service.substring("/services/".length());
    }
}
