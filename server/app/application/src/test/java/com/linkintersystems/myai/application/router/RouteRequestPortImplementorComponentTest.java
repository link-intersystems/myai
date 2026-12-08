package com.linkintersystems.myai.application.router;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import com.linkintersystems.myai.domain.routing.EffortOverride;
import com.linkintersystems.myai.domain.routing.RouterApiMode;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.Effort;
import com.linkintersystems.myai.plugin.api.InferenceRequest;
import com.linkintersystems.myai.plugin.api.RequestKind;
import com.linkintersystems.myai.plugin.api.RoutingDecision;
import com.linkintersystems.myai.port.in.router.RouterCaller;
import com.linkintersystems.myai.port.in.router.RouterRequest;
import com.linkintersystems.myai.port.in.router.RoutingStrategyChanges;
import com.linkintersystems.myai.port.out.router.ForwardedRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RouteRequestPortImplementorComponentTest {

    private static final String MESSAGE = "{\"model\":\"claude-opus-5-5\",\"messages\":[{\"role\":\"user\",\"content\":\"fix the bug\"}]}";

    private final RouterFixture fixture = new RouterFixture();
    private final RouteRequestPortImplementor router = fixture.router();

    @Test
    void rejectsEveryRequestWhileNoRoutingStrategyIsActive() throws IOException {
        CapturedResponse response = route("POST", "/v1/messages", MESSAGE);

        assertThat(response.status()).isEqualTo(503);
        assertThat(response.body()).contains("No routing strategy is active");
        assertThat(fixture.forwarding.forwarded()).isEmpty();
    }

    @Test
    void rejectsEveryRequestWhenThePluginOfTheActiveStrategyIsGone() throws IOException {
        activate();
        fixture.installPlugins(List.of());

        CapturedResponse response = route("POST", "/v1/messages", MESSAGE);

        assertThat(response.status()).isEqualTo(503);
        assertThat(response.body()).contains("The plugin of the active routing strategy Fake is missing");
    }

    @Test
    void rejectsEveryRequestAgainOnceTheActiveStrategyIsDeactivated() throws IOException {
        activate();
        fixture.activation().deactivate();

        assertThat(route("POST", "/v1/messages", MESSAGE).body()).contains("No routing strategy is active");
    }

    @Test
    void decidesWithTheSettingsOfTheActiveOfSeveralStrategiesOfOneType() throws IOException {
        RoutingStrategyId careful = fixture.fakeStrategy("Careful");
        RoutingStrategyId fast = fixture.fakeStrategy("Fast");
        fixture.editing().submit(fast, new RoutingStrategyChanges(new RoutingStrategyName("Fast"), Optional.empty(), Map.of("level", List.of("9"))));
        fixture.activation().activate(fast);

        route("POST", "/v1/messages", MESSAGE);
        assertThat(fixture.strategy.lastSettings().get("level")).contains("9");

        fixture.activation().activate(careful);
        route("POST", "/v1/messages", MESSAGE);
        assertThat(fixture.strategy.lastSettings().get("level")).contains("1");
    }

    @Test
    void forwardsToTheChosenModelOfARunningServiceWithItsCredentialsAndStreamsTheAnswer() throws IOException {
        activate();
        LlmServiceId ollama = fixture.managedService("Ollama", "s3cret");
        fixture.start(ollama);
        fixture.strategy.decide(request -> new RoutingDecision.RouteTo(ollama.value(), "qwen3-coder:30b"));
        fixture.forwarding.respond(200, Map.of("Content-Type", "text/event-stream"), "event: a\ndata: 1\n\nevent: b\ndata: 2\n\n");

        CapturedResponse response = route("POST", "/v1/messages", MESSAGE,
                Map.of("Content-Type", "application/json", "anthropic-version", "2023-06-01", "x-api-key", "client-key",
                        "Authorization", "Bearer client"));

        ForwardedRequest forwarded = fixture.forwarding.forwarded().getFirst();
        assertThat(forwarded.uri()).hasToString("http://c1:8000/v1/messages");
        assertThat(new String(forwarded.body(), StandardCharsets.UTF_8)).contains("\"model\":\"qwen3-coder:30b\"").contains("fix the bug");
        assertThat(forwarded.headers()).containsEntry("Authorization", "Bearer s3cret").containsEntry("anthropic-version", "2023-06-01")
                .doesNotContainKey("x-api-key");
        assertThat(response.status()).isEqualTo(200);
        assertThat(response.headers()).containsEntry("Content-Type", "text/event-stream");
        assertThat(response.body()).isEqualTo("event: a\ndata: 1\n\nevent: b\ndata: 2\n\n");
    }

    @Test
    void tellsTheStrategyKindModelAndTheLatestUserText() throws IOException {
        activate();

        route("POST", "/v1/messages", MESSAGE);
        route("GET", "/v1/models", "");
        route("POST", "/v1/chat/completions", "{\"model\":\"m\",\"messages\":[{\"role\":\"user\",\"content\":\"hi\"}]}");

        assertThat(fixture.strategy.requests()).extracting(InferenceRequest::kind, InferenceRequest::model, InferenceRequest::routingText).containsExactly(
                        tuple(RequestKind.MESSAGES, Optional.of("claude-opus-5-5"), "fix the bug"),
                        tuple(RequestKind.MODELS, Optional.empty(), ""),
                        tuple(RequestKind.CHAT_COMPLETIONS, Optional.of("m"), "hi"));
    }

    @Test
    void answersWithAnErrorWhenTheChosenServiceIsStoppedOrGone() throws IOException {
        activate();
        LlmServiceId stopped = fixture.managedService("Ollama", "t");
        fixture.strategy.decide(request -> new RoutingDecision.RouteTo(stopped.value(), "m"));

        CapturedResponse notRunning = route("POST", "/v1/messages", MESSAGE);
        assertThat(notRunning.status()).isEqualTo(503);
        assertThat(notRunning.body()).startsWith("MESSAGES error 503").contains("Ollama is not running");

        fixture.strategy.decide(request -> new RoutingDecision.RouteTo("deleted-service", "m"));
        assertThat(route("POST", "/v1/chat/completions", MESSAGE).body())
                .startsWith("CHAT_COMPLETIONS error 503").contains("There is no service deleted-service");
        assertThat(fixture.forwarding.forwarded()).isEmpty();
    }

    @Test
    void forwardsAnyPathUnchangedToAnExternalServiceAndReplacesTheModelOnlyIfTheBodyHasOne() throws IOException {
        activate();
        LlmServiceId remote = fixture.externalService("Remote");
        fixture.strategy.decide(request -> new RoutingDecision.ForwardUnchanged(remote.value(), Optional.of("qwen3")));

        route("GET", "/api/tags", "");
        route("POST", "/v1/chat/completions", MESSAGE);

        assertThat(fixture.forwarding.forwarded()).extracting(request -> request.method() + " " + request.uri())
                .containsExactly("GET https://ai.example/strata/api/tags", "POST https://ai.example/strata/v1/chat/completions");
        assertThat(fixture.forwarding.forwarded().getFirst().body()).isEmpty();
        assertThat(new String(fixture.forwarding.forwarded().getLast().body(), StandardCharsets.UTF_8)).contains("\"model\":\"qwen3\"");
    }

    @Test
    void rejectsARequestRoutedToADeactivatedExternalServiceAndListsNoModelsOfIt() throws IOException {
        activate();
        LlmServiceId remote = fixture.externalService("Remote");
        fixture.deactivate(remote);
        fixture.strategy.decide(request -> new RoutingDecision.RouteTo(remote.value(), "qwen3"));

        CapturedResponse rejected = route("POST", "/v1/messages", MESSAGE);

        assertThat(rejected.status()).isEqualTo(503);
        assertThat(rejected.body()).contains("Remote is deactivated");
        assertThat(fixture.forwarding.forwarded()).isEmpty();
        assertThat(fixture.strategy.lastContext().services()).extracting(target -> target.name() + " " + target.reachable())
                .containsExactly("Remote false");
        assertThat(fixture.strategy.lastContext().connectionTo(remote.value())).isEmpty();
        assertThat(fixture.directory().modelsOf(remote.value())).isEmpty();
    }

    @Test
    void translatesBetweenTheApisWhenTheServiceDoesNotSpeakTheClientsOne() throws IOException {
        activate();
        LlmServiceId openAiOnly = fixture.externalService("Remote");
        fixture.strategy.decide(request -> new RoutingDecision.RouteTo(openAiOnly.value(), "qwen3"));
        fixture.forwarding.respond(200, Map.of("Content-Type", "application/json"), "{}");

        CapturedResponse response = route("POST", "/v1/messages?beta=true", MESSAGE);

        ForwardedRequest forwarded = fixture.forwarding.forwarded().getFirst();
        assertThat(forwarded.uri()).hasToString("https://ai.example/strata/v1/chat/completions?beta=true");
        assertThat(new String(forwarded.body(), StandardCharsets.UTF_8)).startsWith("ANTHROPIC->OPENAI {\"model\":\"qwen3\"");
        assertThat(response.body()).isEqualTo("OPENAI->ANTHROPIC {}");
    }

    @Test
    void leavesTheClientsEffortAloneWithoutAnOverride() throws IOException {
        activate();
        LlmServiceId remote = fixture.externalService("Remote");
        fixture.strategy.decide(request -> new RoutingDecision.RouteTo(remote.value(), "qwen3"));

        route("POST", "/v1/chat/completions", MESSAGE);

        assertThat(forwardedBody()).doesNotContain("effort");
    }

    @Test
    void setsTheEffortOfTheChosenRouteInTheApiTheServiceIsSentIn() throws IOException {
        activate();
        LlmServiceId openAiOnly = fixture.externalService("Remote");
        fixture.strategy.decide(request -> new RoutingDecision.RouteTo(openAiOnly.value(), "qwen3", Optional.of(Effort.LOW)));

        route("POST", "/v1/messages", MESSAGE);

        assertThat(forwardedBody()).startsWith("ANTHROPIC->OPENAI {\"model\":\"qwen3\"").endsWith(" effort OPENAI LOW");
    }

    @Test
    void theStrategyTurnsThinkingOffForTheRoutesRequests() throws IOException {
        RoutingStrategyId strategy = fixture.fakeStrategy("Fake");
        fixture.activation().activate(strategy);
        fixture.editing().submit(strategy, new RoutingStrategyChanges(new RoutingStrategyName("Fake"), Optional.empty(),
                Optional.of(EffortOverride.OFF), Map.of("level", List.of("1"))));
        LlmServiceId remote = fixture.externalService("Remote");
        fixture.strategy.decide(request -> new RoutingDecision.RouteTo(remote.value(), "qwen3", Optional.of(Effort.HIGH)));

        route("POST", "/v1/chat/completions", MESSAGE);

        assertThat(forwardedBody()).endsWith(" effort OPENAI OFF");
    }

    @Test
    void theStrategysEffortReplacesTheRoutesForEveryInferenceRequest() throws IOException {
        RoutingStrategyId strategy = fixture.fakeStrategy("Fake");
        fixture.activation().activate(strategy);
        fixture.editing().submit(strategy, new RoutingStrategyChanges(new RoutingStrategyName("Fake"), Optional.empty(),
                Optional.of(EffortOverride.MAX), Map.of("level", List.of("1"))));
        LlmServiceId remote = fixture.externalService("Remote");
        fixture.strategy.decide(request -> request.kind() == RequestKind.OTHER
                ? new RoutingDecision.ForwardUnchanged(remote.value(), Optional.empty())
                : new RoutingDecision.RouteTo(remote.value(), "qwen3", Optional.of(Effort.LOW)));

        route("POST", "/v1/chat/completions", MESSAGE);
        route("POST", "/v1/embeddings", MESSAGE);

        assertThat(fixture.forwarding.forwarded()).extracting(forwarded -> new String(forwarded.body(), StandardCharsets.UTF_8))
                .satisfiesExactly(
                        chat -> assertThat(chat).endsWith(" effort OPENAI MAX"),
                        other -> assertThat(other).doesNotContain("effort"));
    }

    @Test
    void rejectsRequestsThatCannotBeTranslated() throws IOException {
        activate();
        LlmServiceId openAiOnly = fixture.externalService("Remote");
        fixture.strategy.decide(request -> new RoutingDecision.ForwardUnchanged(openAiOnly.value(), Optional.empty()));

        CapturedResponse response = route("POST", "/v1/messages", "untranslatable");

        assertThat(response.status()).isEqualTo(400);
        assertThat(fixture.forwarding.forwarded()).isEmpty();
    }

    @Test
    void forwardsWithoutTranslationWhenTheServiceSpeaksTheClientsApi() throws IOException {
        activate();
        LlmServiceId remote = fixture.externalService("Remote");
        fixture.strategy.decide(request -> new RoutingDecision.RouteTo(remote.value(), "qwen3"));

        route("POST", "/v1/chat/completions", MESSAGE);

        assertThat(fixture.forwarding.forwarded().getFirst().uri()).hasToString("https://ai.example/strata/v1/chat/completions");
        assertThat(new String(fixture.forwarding.forwarded().getFirst().body(), StandardCharsets.UTF_8)).startsWith("{");
    }

    @Test
    void answersModelListsAndRejectionsOfTheStrategyItself() throws IOException {
        activate();
        fixture.strategy.decide(request -> request.kind() == RequestKind.MODELS
                ? new RoutingDecision.ListModels(List.of("fast", "coding"))
                : new RoutingDecision.Reject(400, "unknown model"));

        assertThat(route("GET", "/v1/models", "").body()).isEqualTo("OPENAI models fast,coding");
        CapturedResponse rejected = route("POST", "/v1/messages", MESSAGE);
        assertThat(rejected.status()).isEqualTo(400);
        assertThat(rejected.body()).contains("unknown model");
    }

    @Test
    void answersModelListsInTheRouterApiModeOfTheActiveStrategy() throws IOException {
        RoutingStrategyId strategy = fixture.fakeStrategy("Fake");
        fixture.activation().activate(strategy);
        fixture.strategy.decide(request -> new RoutingDecision.ListModels(List.of("fast")));

        fixture.editing().submit(strategy, new RoutingStrategyChanges(new RoutingStrategyName("Fake"), Optional.of(RouterApiMode.ANTHROPIC),
                Map.of("level", List.of("1"))));

        assertThat(route("GET", "/v1/models", "").body()).isEqualTo("ANTHROPIC models fast");
    }

    @Test
    void givesTheStrategyAuthenticatedConnectionsToReachableServices() throws IOException {
        activate();
        LlmServiceId ollama = fixture.managedService("Ollama", "s3cret");
        LlmServiceId stopped = fixture.managedService("Stopped", "t");
        fixture.start(ollama);
        fixture.http.respond("POST", "http://c1:8000/v1/systemone", 200, "{\"answers\":{}}");

        route("GET", "/v1/models", "");

        assertThat(fixture.strategy.lastContext().connectionTo(stopped.value())).isEmpty();
        assertThat(fixture.strategy.lastContext().connectionTo(ollama.value()).orElseThrow()
                .post("/v1/systemone", "{}").body()).isEqualTo("{\"answers\":{}}");
        assertThat(fixture.http.headers()).containsExactly(Map.of("Authorization", "Bearer s3cret"));
    }

    @Test
    void givesTheStrategyTheServicesItCanRouteTo() throws IOException {
        activate();
        LlmServiceId ollama = fixture.managedService("Ollama", "t");
        fixture.externalService("Remote");
        fixture.start(ollama);

        route("GET", "/v1/models", "");

        assertThat(fixture.strategy.lastContext().services()).extracting(target -> target.name() + " " + target.reachable())
                .containsExactlyInAnyOrder("Ollama true", "Remote true");
    }

    @Test
    void routesToTheRunningOneOfTheServicesSharingAUrlNameAndOffersThemAsOneTarget() throws IOException {
        activate();
        LlmServiceId old = fixture.managedService("Ollama old", "t", "ollama");
        LlmServiceId current = fixture.managedService("Ollama", "t", "ollama");
        fixture.start(old);
        fixture.start(current);
        fixture.strategy.decide(request -> new RoutingDecision.RouteTo("ollama", "qwen3-coder:30b"));
        fixture.forwarding.respond(200, Map.of("Content-Type", "application/json"), "{}");

        route("POST", "/v1/messages", MESSAGE, Map.of("Content-Type", "application/json"));

        assertThat(fixture.forwarding.forwarded().getFirst().uri()).hasToString("http://c2:8000/v1/messages");
        assertThat(fixture.strategy.lastContext().services()).extracting(target -> target.id() + " " + target.name())
                .containsExactly("ollama Ollama");
    }

    private String forwardedBody() {
        return new String(fixture.forwarding.forwarded().getFirst().body(), StandardCharsets.UTF_8);
    }

    private void activate() {
        fixture.activation().activate(fixture.fakeStrategy("Fake"));
    }

    private CapturedResponse route(String method, String path, String body) throws IOException {
        return route(method, path, body, Map.of("Content-Type", "application/json"));
    }

    private CapturedResponse route(String method, String path, String body, Map<String, String> headers) throws IOException {
        CapturedResponse response = new CapturedResponse();
        router.route(new RouterRequest(method, path, headers, body.getBytes(StandardCharsets.UTF_8), RouterCaller.ANONYMOUS), response);
        return response;
    }
}
