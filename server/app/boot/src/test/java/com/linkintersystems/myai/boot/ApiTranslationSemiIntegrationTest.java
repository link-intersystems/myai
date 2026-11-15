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
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ApiTranslationSemiIntegrationTest {

    @TempDir
    private Path root;

    private final ForwardingPortMock forwarding = new ForwardingPortMock();

    @BeforeEach
    void bundleThePlugins() throws IOException {
        new BuiltPlugins().copyTo(root.resolve("bundled"));
        Files.createDirectories(root.resolve("proc"));
    }

    @Test
    void streamsAnAnthropicConversationThroughAnOpenAiOnlyService() throws Exception {
        forwarding.respond(200, Map.of("Content-Type", "text/event-stream"),
                "data: {\"id\":\"x\",\"model\":\"qwen3.8\",\"choices\":[{\"delta\":{\"content\":\"Hi\"}}]}\n\n"
                        + "data: {\"id\":\"x\",\"model\":\"qwen3.8\",\"choices\":[{\"delta\":{},\"finish_reason\":\"stop\"}]}\n\n"
                        + "data: [DONE]\n\n");
        try (RunningMyai myai = new RunningMyai(root, new ContainerRuntimePortMock(), new ServiceHttpPortMock(), forwarding)) {
            String strata = addRemote(myai, "https://strata.example");
            String strategy = myai.routingStrategy("passthrough", "Direct");
            myai.post(strategy, Map.of("strategy-name", List.of("Direct"), "service", List.of(strata), "model", List.of("")));
            myai.post(strategy + "/activate", Map.of());

            HttpResponse<String> response = send(myai, "{\"model\":\"claude-opus-5-5\",\"max_tokens\":100,\"stream\":true,"
                    + "\"system\":\"Be brief.\",\"messages\":[{\"role\":\"user\",\"content\":\"hello\"}]}");

            assertThat(forwarding.forwarded().getFirst().uri()).hasToString("https://strata.example/v1/chat/completions");
            assertThat(new String(forwarding.forwarded().getFirst().body(), StandardCharsets.UTF_8))
                    .contains("{\"role\":\"system\",\"content\":\"Be brief.\"}").contains("\"stream_options\":{\"include_usage\":true}");
            assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(type -> assertThat(type).startsWith("text/event-stream"));
            assertThat(response.body()).contains("event: message_start").contains("\"text\":\"Hi\"")
                    .contains("\"stop_reason\":\"end_turn\"").endsWith("event: message_stop\ndata: {\"type\":\"message_stop\"}\n\n");
        }
    }

    private String addRemote(RunningMyai myai, String url) throws Exception {
        HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("openai-compatible"), "name", List.of("Strata")));
        String location = created.headers().firstValue("Location").orElseThrow();
        String service = location.substring(location.indexOf("/services/"));
        myai.post(service, Map.of("service-name", List.of("Strata"), "url", List.of(url)));
        return service.substring("/services/".length());
    }

    private HttpResponse<String> send(RunningMyai myai, String body) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(HttpRequest.newBuilder(URI.create(myai.baseUrl() + "/router/v1/messages"))
                    .header("Content-Type", "application/json").header("x-api-key", myai.apiToken())
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                    HttpResponse.BodyHandlers.ofString());
        }
    }
}
