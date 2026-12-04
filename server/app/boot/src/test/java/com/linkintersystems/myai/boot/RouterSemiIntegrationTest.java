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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RouterSemiIntegrationTest {

    private static final String MESSAGE = "{\"model\":\"claude-opus-5-5\",\"stream\":true,\"messages\":[{\"role\":\"user\",\"content\":\"hi\"}]}";

    @TempDir
    private Path root;

    private final ContainerRuntimePortMock containers = new ContainerRuntimePortMock();
    private final ForwardingPortMock forwarding = new ForwardingPortMock();

    @BeforeEach
    void bundleTheGreetingPlugin() throws IOException {
        new TestPluginJar("1.0").writeTo(root.resolve("bundled"));
        Files.createDirectories(root.resolve("proc"));
    }

    @Test
    void rejectsRequestsInTheClientsApiUntilAStrategyIsActive() throws Exception {
        try (RunningMyai myai = running()) {
            HttpResponse<String> response = send(myai, "POST", "/router/v1/messages", MESSAGE);

            assertThat(response.statusCode()).isEqualTo(503);
            assertThat(response.body()).startsWith("{\"type\":\"error\"").contains("No routing strategy is active");
            assertThat(myai.get("/routing").body()).contains("Greeting routing").contains("No routing strategy is active");
        }
    }

    @Test
    void routesToTheChosenModelOfARunningServiceAndStreamsTheAnswerBack() throws Exception {
        forwarding.respond(200, Map.of("Content-Type", "text/event-stream"), "event: message_start\ndata: {}\n\n");
        try (RunningMyai myai = running()) {
            String service = add(myai);
            myai.post(service + "/start", Map.of());
            assertThat(myai.post(myai.routingStrategy("greeting-routing", "Greeting") + "/activate", Map.of()).statusCode())
                    .isEqualTo(302);

            HttpResponse<String> response = send(myai, "POST", "/router/v1/messages?beta=true", MESSAGE);

            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(type -> assertThat(type).startsWith("text/event-stream"));
            assertThat(response.body()).isEqualTo("event: message_start\ndata: {}\n\n");
            ForwardedRequest forwarded = forwarding.forwarded().getFirst();
            assertThat(forwarded.uri()).hasToString("http://c1:8000/v1/messages?beta=true");
            assertThat(new String(forwarded.body(), StandardCharsets.UTF_8)).startsWith("{\"model\":\"greeted\",\"stream\":true");
            assertThat(myai.get("/routing").body()).contains("active");
        }
    }

    @Test
    void showsTheTokensPerSecondOfRouterResponsesOnTheDashboardUntilAnAdminSwitchesItOff() throws Exception {
        forwarding.respond(200, Map.of("Content-Type", "application/json"), "{\"usage\":{\"output_tokens\":42}}");
        try (RunningMyai myai = running()) {
            String service = add(myai);
            myai.post(service + "/start", Map.of());
            myai.post(myai.routingStrategy("greeting-routing", "Greeting") + "/activate", Map.of());

            send(myai, "POST", "/router/v1/messages", MESSAGE);

            assertThat(myai.get("/").body()).contains("greeted:").contains("tok/s");
            assertThat(myai.post("/routing/throughput", Map.of()).statusCode()).isEqualTo(302);
            assertThat(myai.get("/").body()).doesNotContain("tok/s");
            assertThat(myai.get("/routing").body()).contains("Measure the tokens per second");
        }
    }

    @Test
    void listsTheStrategysModelsInOpenAiFormat() throws Exception {
        try (RunningMyai myai = running()) {
            myai.post(myai.routingStrategy("greeting-routing", "Greeting") + "/activate", Map.of());

            assertThat(send(myai, "GET", "/router/v1/models", "").body())
                    .isEqualTo("{\"object\":\"list\",\"data\":[{\"id\":\"greeted\",\"object\":\"model\",\"owned_by\":\"myai\"}]}");
        }
    }

    @Test
    void rejectsRequestsAgainOnceTheActiveStrategyIsDeactivated() throws Exception {
        try (RunningMyai myai = running()) {
            myai.post(myai.routingStrategy("greeting-routing", "Greeting") + "/activate", Map.of());

            assertThat(myai.post("/routing/deactivate", Map.of()).statusCode()).isEqualTo(302);

            assertThat(send(myai, "GET", "/router/v1/models", "").statusCode()).isEqualTo(503);
            assertThat(myai.get("/routing").body()).contains("No routing strategy is active");
        }
    }

    @Test
    void rejectsEveryRequestOnceThePluginOfTheActiveStrategyIsDeleted() throws Exception {
        try (RunningMyai myai = running()) {
            myai.post(myai.routingStrategy("greeting-routing", "Greeting") + "/activate", Map.of());
        }
        Files.delete(root.resolve("plugins/greeting-routing-1.0.jar"));

        try (RunningMyai myai = running()) {
            assertThat(send(myai, "POST", "/router/v1/chat/completions", MESSAGE).statusCode()).isEqualTo(503);
            assertThat(myai.get("/routing").body()).contains("Greeting").contains("unknown type greeting-routing");
            assertThat(myai.get("/routing").body()).contains("has no plugin");
        }
    }

    private RunningMyai running() {
        return new RunningMyai(root, containers, new ServiceHttpPortMock(), forwarding);
    }

    private String add(RunningMyai myai) throws Exception {
        HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("greeting"), "name", List.of("Hello")));
        String location = created.headers().firstValue("Location").orElseThrow();
        return location.substring(location.indexOf("/services/"));
    }

    private HttpResponse<String> send(RunningMyai myai, String method, String path, String body) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(myai.baseUrl() + path))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + myai.apiToken())
                    .method(method, body.isEmpty() ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body))
                    .build();
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }
}
