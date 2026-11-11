package com.linkintersystems.router;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@org.junit.jupiter.api.extension.ExtendWith(org.springframework.boot.test.system.OutputCaptureExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RouterControllerTest {
    static final FakeServer fake = new FakeServer();

    static final String CONFIG = "/app/api/router-config";
    static final String SYSTEMONE = "/cpu/v1/systemone";
    static final String MESSAGES = "/gpu/v1/messages";
    static final String CHAT_COMPLETIONS = "/gpu/v1/chat/completions";

    static final String APP_CONFIG = """
            {"routerModel": "classifier:1b", "instructions": "Pick one.", "defaultRoute": "big",
             "routes": [{"name": "small", "model": "small-model", "condition": "Easy."},
                        {"name": "big", "model": "big-model", "condition": "Hard."}]}""";

    static final String REQUEST = """
            {"model": "claude", "messages": [{"role": "user", "content": "Fix the bug"}]}""";

    static final String BYPASS_CONFIG = "{\"bypass\": {\"server\": \"AI Router\", \"url\": \"" + fake.url("/bypass") + "/\"}}";

    @DynamicPropertySource
    static void urls(DynamicPropertyRegistry registry) {
        registry.add("router.myai-app-url", () -> fake.url("/app"));
        registry.add("router.ollama-url", () -> fake.url("/gpu"));
        registry.add("router.ollama-router-url", () -> fake.url("/cpu/"));
    }

    @LocalServerPort
    int port;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    RouterProperties properties;

    final HttpClient client = HttpClient.newHttpClient();

    @BeforeEach
    void reset() {
        fake.reset();
    }

    void stubModels(String choice) {
        fake.stub("POST", SYSTEMONE, "{\"answers\": {\"route\": {\"choice\": \"" + choice + "\"}}}");
        fake.stub("POST", MESSAGES, "{\"ok\": true}");
    }

    HttpResponse<String> send(String method, String path, String body, String... headers) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body))
                .header("Content-Type", "application/json");
        if (headers.length > 0) builder.headers(headers);
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    JsonNode json(String body) throws Exception {
        return mapper.readTree(body);
    }

    static Set<String> names(JsonNode object) {
        var names = new java.util.HashSet<String>();
        object.fieldNames().forEachRemaining(names::add);
        return names;
    }

    JsonNode sent(String uri) throws Exception {
        return json(fake.last("POST", uri).body());
    }

    @Test
    void usesConfigurationFromMyaiApp() throws Exception {
        fake.stub("GET", CONFIG, APP_CONFIG);
        stubModels("small");

        assertEquals(200, send("POST", "/v1/messages", REQUEST).statusCode());

        var classifier = sent(SYSTEMONE);
        assertEquals("classifier:1b", classifier.path("model").asText());
        assertEquals("Pick one.", classifier.at("/questions/route/instructions").asText());
        assertEquals(json("{\"small\": \"Easy.\", \"big\": \"Hard.\"}"), classifier.at("/questions/route/criteria"));
        assertEquals("small-model", sent(MESSAGES).path("model").asText());
    }

    @Test
    void fetchesConfigurationForEveryRequest() throws Exception {
        fake.stub("GET", CONFIG, APP_CONFIG);
        stubModels("small");

        send("POST", "/v1/messages", REQUEST);
        fake.stub("GET", CONFIG, APP_CONFIG.replace("small-model", "other-model"));
        send("POST", "/v1/messages", REQUEST);

        assertEquals(2, fake.calls("GET", CONFIG).size());
        assertEquals("other-model", sent(MESSAGES).path("model").asText());
    }

    @ParameterizedTest
    @ValueSource(strings = {"500", "404", "not json", "{\"routes\": []}", "default-gone", "unreachable"})
    void fallsBackToDefaultsWhenMyaiAppFails(String failure) throws Exception {
        switch (failure) {
            case "500", "404" -> fake.stub("GET", CONFIG, Integer.parseInt(failure), "");
            case "default-gone" -> fake.stub("GET", CONFIG, APP_CONFIG.replace("\"defaultRoute\": \"big\"", "\"defaultRoute\": \"gone\""));
            case "unreachable" -> { } // unstubbed: answers 599
            default -> fake.stub("GET", CONFIG, failure);
        }
        stubModels("reasoning");

        assertEquals(200, send("POST", "/v1/messages", REQUEST).statusCode());

        var defaults = properties.defaults();
        var classifier = sent(SYSTEMONE);
        assertEquals(defaults.routerModel(), classifier.path("model").asText());
        assertEquals(defaults.models().keySet(), names(classifier.at("/questions/route/criteria")));
        assertEquals(defaults.models().get("reasoning"), sent(MESSAGES).path("model").asText());
    }

    @Test
    void defaultRouteIsUsedWithoutRoutingText() throws Exception {
        fake.stub("GET", CONFIG, APP_CONFIG);
        stubModels("small");

        send("POST", "/v1/messages", "{\"model\": \"claude\", \"messages\": []}");

        assertTrue(fake.calls("POST", SYSTEMONE).isEmpty());
        assertEquals("big-model", sent(MESSAGES).path("model").asText());
    }

    @Test
    void singleRouteIsUsedWithoutClassification() throws Exception {
        fake.stub("GET", CONFIG, """
                {"routerModel": "classifier:1b", "instructions": "Pick one.", "defaultRoute": "big",
                 "routes": [{"name": "big", "model": "big-model", "condition": "Hard."}]}""");
        stubModels("small");

        assertEquals(200, send("POST", "/v1/messages", REQUEST).statusCode());

        assertTrue(fake.calls("POST", SYSTEMONE).isEmpty());
        assertEquals("big-model", sent(MESSAGES).path("model").asText());
    }

    @Test
    void forwardsAnthropicHeadersAndStreamsTheAnswer() throws Exception {
        fake.stub("GET", CONFIG, APP_CONFIG);
        fake.stub("POST", SYSTEMONE, "{\"answers\": {\"route\": {\"choice\": \"small\"}}}");
        fake.stub("POST", MESSAGES, "{\"content\": \"hello\"}");

        var response = send("POST", "/v1/messages", REQUEST, "anthropic-beta", "tools-1");

        assertEquals("{\"content\": \"hello\"}", response.body());
        var call = fake.last("POST", MESSAGES);
        assertEquals("ollama", call.header("x-api-key"));
        assertEquals("2023-06-01", call.header("anthropic-version"));
        assertEquals("tools-1", call.header("anthropic-beta"));
    }

    @Test
    void reportsOllamaErrors() throws Exception {
        fake.stub("GET", CONFIG, APP_CONFIG);
        fake.stub("POST", SYSTEMONE, "{\"answers\": {\"route\": {\"choice\": \"small\"}}}");
        fake.stub("POST", MESSAGES, 400, "model not found");

        var response = send("POST", "/v1/messages", REQUEST);

        assertEquals(400, response.statusCode());
        assertEquals("ollama_error", json(response.body()).at("/error/type").asText());
        assertEquals("model not found", json(response.body()).at("/error/message").asText());
    }

    @Test
    void healthReportsEffectiveConfiguration() throws Exception {
        fake.stub("GET", CONFIG, APP_CONFIG);

        var health = json(send("GET", "/health", null).body());

        assertEquals("myai-app", health.path("config_source").asText());
        assertEquals("routed", health.path("mode").asText());
        assertEquals(json("{\"small\": \"small-model\", \"big\": \"big-model\"}"), health.path("routes"));

        fake.reset();
        health = json(send("GET", "/health", null).body());

        assertEquals("default", health.path("config_source").asText());
        assertEquals(Set.of("fast", "coding", "reasoning", "large_context"), names(health.path("routes")));
    }

    @Test
    void listsRoutedModelForOpenAiClients() throws Exception {
        var response = send("GET", "/v1/models", null);

        assertEquals(200, response.statusCode());
        assertEquals("auto", json(response.body()).at("/data/0/id").asText());
        assertEquals(1, json(response.body()).path("data").size());
    }

    @Test
    void routesOpenAiChatCompletions() throws Exception {
        fake.stub("GET", CONFIG, APP_CONFIG);
        fake.stub("POST", SYSTEMONE, "{\"answers\": {\"route\": {\"choice\": \"small\"}}}");
        fake.stub("POST", CHAT_COMPLETIONS, "{\"ok\": true}");

        var response = send("POST", "/v1/chat/completions", """
                {"model": "auto", "stream": true, "messages": [
                  {"role": "system", "content": "You are helpful."},
                  {"role": "user", "content": [{"type": "text", "text": "Fix it"}]}]}""");

        assertEquals(200, response.statusCode());
        assertEquals("Fix it", sent(SYSTEMONE).path("state").asText());
        var forwarded = sent(CHAT_COMPLETIONS);
        assertEquals("small-model", forwarded.path("model").asText());
        assertTrue(forwarded.path("stream").asBoolean());
        assertEquals("Bearer ollama", fake.last("POST", CHAT_COMPLETIONS).header("authorization"));
    }

    @Test
    void chatCompletionsReportsRoutingFailure() throws Exception {
        fake.stub("GET", CONFIG, APP_CONFIG);
        fake.stub("POST", SYSTEMONE, 500, "boom");

        var response = send("POST", "/v1/chat/completions", REQUEST);

        assertEquals(500, response.statusCode());
        assertEquals("router_error", json(response.body()).at("/error/type").asText());
    }

    @Test
    void bypassForwardsRequestsUnchanged() throws Exception {
        fake.stub("GET", CONFIG, BYPASS_CONFIG);
        fake.stub("POST", "/bypass/v1/messages", "{\"ok\": true}");

        var response = send("POST", "/v1/messages", REQUEST.replace("claude", "qwen3:8b"), "x-api-key", "client-key");

        assertEquals(200, response.statusCode());
        assertEquals(json("{\"ok\": true}"), json(response.body()));
        assertTrue(fake.calls("POST", SYSTEMONE).isEmpty());
        assertEquals("qwen3:8b", sent("/bypass/v1/messages").path("model").asText());
        assertEquals("client-key", fake.last("POST", "/bypass/v1/messages").header("x-api-key"));
    }

    @Test
    void bypassListsTheServersModels() throws Exception {
        fake.stub("GET", CONFIG, BYPASS_CONFIG);
        var models = "{\"object\": \"list\", \"data\": [{\"id\": \"qwen3:8b\"}, {\"id\": \"tev1:4b\"}]}";
        fake.stub("GET", "/bypass/v1/models", models);

        assertEquals(json(models), json(send("GET", "/v1/models", null).body()));
    }

    @Test
    void bypassForwardsOtherPathsWithQuery() throws Exception {
        fake.stub("GET", CONFIG, BYPASS_CONFIG);
        fake.stub("GET", "/bypass/api/tags?x=1", "{\"models\": []}");

        assertEquals(json("{\"models\": []}"), json(send("GET", "/api/tags?x=1", null).body()));
    }

    @Test
    void otherPathsAreNotFoundWhileRouting() throws Exception {
        fake.stub("GET", CONFIG, APP_CONFIG);

        assertEquals(404, send("GET", "/api/tags", null).statusCode());
    }

    @Test
    void healthReportsBypass() throws Exception {
        fake.stub("GET", CONFIG, BYPASS_CONFIG);

        var health = json(send("GET", "/health", null).body());

        assertEquals("bypassed", health.path("mode").asText());
        assertEquals("AI Router", health.at("/bypass/server").asText());
    }

    @Test
    void invalidBypassFallsBackToDefaults() throws Exception {
        fake.stub("GET", CONFIG, "{\"bypass\": {\"url\": \"ftp://x\"}}");

        assertEquals("default", json(send("GET", "/health", null).body()).path("config_source").asText());
    }

    @Test
    void routesToTheRoutesOwnServerWithItsToken() throws Exception {
        fake.stub("GET", CONFIG, APP_CONFIG.replace("\"model\": \"big-model\",",
                "\"model\": \"big-model\", \"server\": \"Strata\", \"url\": \"" + fake.url("/strata") + "/\", \"token\": \"secret\","));
        stubModels("big");
        fake.stub("POST", "/strata/v1/messages", "{\"ok\": true}");
        fake.stub("POST", "/strata/v1/chat/completions", "{\"ok\": true}");

        assertEquals(200, send("POST", "/v1/messages", REQUEST).statusCode());
        assertEquals(200, send("POST", "/v1/chat/completions", REQUEST).statusCode());

        assertTrue(fake.calls("POST", MESSAGES).isEmpty());
        assertEquals("big-model", sent("/strata/v1/messages").path("model").asText());
        var call = fake.last("POST", "/strata/v1/messages");
        assertEquals("Bearer secret", call.header("authorization"));
        assertEquals("secret", call.header("x-api-key"));
        assertEquals("Bearer secret", fake.last("POST", "/strata/v1/chat/completions").header("authorization"));
    }

    @Test
    void routesWithoutAServerGoToTheMainOllama() throws Exception {
        fake.stub("GET", CONFIG, APP_CONFIG.replace("\"model\": \"big-model\",",
                "\"model\": \"big-model\", \"server\": \"Strata\", \"url\": \"" + fake.url("/strata") + "\","));
        stubModels("small");

        assertEquals(200, send("POST", "/v1/messages", REQUEST).statusCode());

        assertEquals("small-model", sent(MESSAGES).path("model").asText());
        assertEquals("ollama", fake.last("POST", MESSAGES).header("x-api-key"));
    }

    @Test
    void routeWithAnInvalidUrlFallsBackToDefaults() throws Exception {
        fake.stub("GET", CONFIG, APP_CONFIG.replace("\"model\": \"big-model\",",
                "\"model\": \"big-model\", \"url\": \"ftp://x\","));

        assertEquals("default", json(send("GET", "/health", null).body()).path("config_source").asText());
    }

    @Test
    void bypassWithATokenReplacesTheClientsKey() throws Exception {
        fake.stub("GET", CONFIG, "{\"bypass\": {\"server\": \"Strata\", \"url\": \"" + fake.url("/bypass")
                + "\", \"token\": \"secret\"}}");
        fake.stub("POST", "/bypass/v1/messages", "{\"ok\": true}");

        send("POST", "/v1/messages", REQUEST, "x-api-key", "client-key", "Authorization", "Bearer client");

        var call = fake.last("POST", "/bypass/v1/messages");
        assertEquals("Bearer secret", call.header("authorization"));
        assertEquals("secret", call.header("x-api-key"));
    }

    @Test
    void bypassWithAModelReplacesTheClientsModel() throws Exception {
        fake.stub("GET", CONFIG, "{\"bypass\": {\"server\": \"Strata\", \"url\": \"" + fake.url("/bypass")
                + "\", \"model\": \"qwen3.8\"}}");
        fake.stub("POST", "/bypass/v1/messages", "{\"ok\": true}");
        fake.stub("POST", "/bypass/api/show", "{\"ok\": true}");
        fake.stub("GET", "/bypass/api/tags", "{\"models\": []}");

        send("POST", "/v1/messages", REQUEST);
        send("POST", "/api/show", "{\"name\": \"x\"}");
        send("GET", "/api/tags", null);

        var forwarded = sent("/bypass/v1/messages");
        assertEquals("qwen3.8", forwarded.path("model").asText());
        assertEquals("Fix the bug", forwarded.at("/messages/0/content").asText());
        // Bodies without a model are passed on as they are.
        assertEquals(json("{\"name\": \"x\"}"), sent("/bypass/api/show"));
        assertEquals("", fake.last("GET", "/bypass/api/tags").body());
        assertEquals("qwen3.8", json(send("GET", "/health", null).body()).at("/bypass/model").asText());
    }

    String modelConfig() {
        return """
                {"modelRouting": {
                  "defaultRoute": {"server": "Strata", "url": "%s/", "token": "secret"},
                  "routes": [{"name": "review", "model": "qwen3.8:27b"},
                             {"name": "keep", "server": "Strata", "url": "%s"}]}}"""
                .formatted(fake.url("/strata"), fake.url("/strata"));
    }

    @Test
    void modelRouteReplacesTheModelAndGoesToItsServer() throws Exception {
        fake.stub("GET", CONFIG, modelConfig());
        fake.stub("POST", MESSAGES, "{\"ok\": true}");

        assertEquals(200, send("POST", "/v1/messages", REQUEST.replace("claude", "review")).statusCode());

        assertTrue(fake.calls("POST", SYSTEMONE).isEmpty());
        assertEquals("qwen3.8:27b", sent(MESSAGES).path("model").asText());
        assertEquals("Fix the bug", sent(MESSAGES).at("/messages/0/content").asText());
        assertEquals("ollama", fake.last("POST", MESSAGES).header("x-api-key"));
    }

    @Test
    void modelRouteWithoutModelKeepsTheRequestedModel() throws Exception {
        fake.stub("GET", CONFIG, modelConfig());
        fake.stub("POST", "/strata/v1/chat/completions", "{\"ok\": true}");

        assertEquals(200, send("POST", "/v1/chat/completions", REQUEST.replace("claude", "keep")).statusCode());

        assertEquals("keep", sent("/strata/v1/chat/completions").path("model").asText());
        assertEquals("Bearer ollama", fake.last("POST", "/strata/v1/chat/completions").header("authorization"));
    }

    @Test
    void unknownModelsGoToTheDefaultRouteWithItsToken() throws Exception {
        fake.stub("GET", CONFIG, modelConfig());
        fake.stub("POST", "/strata/v1/messages", "{\"ok\": true}");

        assertEquals(200, send("POST", "/v1/messages", REQUEST).statusCode());

        assertTrue(fake.calls("POST", MESSAGES).isEmpty());
        assertEquals("claude", sent("/strata/v1/messages").path("model").asText());
        var call = fake.last("POST", "/strata/v1/messages");
        assertEquals("Bearer secret", call.header("authorization"));
        assertEquals("secret", call.header("x-api-key"));
    }

    @Test
    void defaultModelRouteCanReplaceTheModel() throws Exception {
        fake.stub("GET", CONFIG, "{\"modelRouting\": {\"defaultRoute\": {\"model\": \"fallback\"}}}");
        fake.stub("POST", MESSAGES, "{\"ok\": true}");

        assertEquals(200, send("POST", "/v1/messages", "{\"messages\": []}").statusCode());

        assertEquals("fallback", sent(MESSAGES).path("model").asText());
    }

    @Test
    void modelRoutingListsTheRouteNamesAndReportsHealth() throws Exception {
        fake.stub("GET", CONFIG, modelConfig());

        var models = json(send("GET", "/v1/models", null).body());
        assertEquals("review", models.at("/data/0/id").asText());
        assertEquals("keep", models.at("/data/1/id").asText());
        assertEquals(2, models.path("data").size());

        var health = json(send("GET", "/health", null).body());
        assertEquals("model", health.path("mode").asText());
        assertEquals("myai-app", health.path("config_source").asText());
        assertEquals("Strata", health.at("/default_route/server").asText());
        assertEquals("CLIENT", health.at("/default_route/model").asText());
        assertEquals("qwen3.8:27b", health.at("/model_routes/review/model").asText());
    }

    @Test
    void invalidModelRoutingFallsBackToDefaults() throws Exception {
        fake.stub("GET", CONFIG, "{\"modelRouting\": {\"routes\": []}}");
        assertEquals("default", json(send("GET", "/health", null).body()).path("config_source").asText());

        fake.stub("GET", CONFIG, "{\"modelRouting\": {\"defaultRoute\": {}, \"routes\": [{\"name\": \"a\"}, {\"name\": \"a\"}]}}");
        assertEquals("default", json(send("GET", "/health", null).body()).path("config_source").asText());
    }

    @Test
    void logsTheRequestedModelAndTheDecisionInEveryMode(org.springframework.boot.test.system.CapturedOutput output)
            throws Exception {
        fake.stub("GET", CONFIG, modelConfig());
        fake.stub("POST", MESSAGES, "{\"ok\": true}");
        send("POST", "/v1/messages", REQUEST.replace("claude", "review"));
        assertTrue(output.getOut().contains("ROUTE mode=model path=/v1/messages requested_model=review -> route=review"
                + " server=main-ollama (" + fake.url("/gpu") + ") target_model=qwen3.8:27b config=myai-app"), output.getOut());

        fake.stub("GET", CONFIG, APP_CONFIG);
        stubModels("small");
        send("POST", "/v1/messages", REQUEST);
        assertTrue(output.getOut().contains("ROUTE mode=content path=/v1/messages requested_model=claude -> route=small"
                + " server=main-ollama (" + fake.url("/gpu") + ") target_model=small-model config=myai-app"), output.getOut());

        fake.stub("GET", CONFIG, BYPASS_CONFIG);
        fake.stub("POST", "/bypass/v1/messages", "{\"ok\": true}");
        send("POST", "/v1/messages", REQUEST);
        assertTrue(output.getOut().contains("ROUTE mode=bypassed path=POST /v1/messages requested_model=claude -> route=bypass"
                + " server=AI Router (" + fake.url("/bypass") + ") target_model=claude config=myai-app model kept (CLIENT)"),
                output.getOut());
    }
}
