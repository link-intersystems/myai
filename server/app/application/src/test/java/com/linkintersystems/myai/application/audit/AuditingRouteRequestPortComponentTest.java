package com.linkintersystems.myai.application.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.domain.audit.RecordedExchange;
import com.linkintersystems.myai.domain.audit.RequestOutcome;
import com.linkintersystems.myai.port.in.router.RouteRequestPort;
import com.linkintersystems.myai.port.in.router.RouterCaller;
import com.linkintersystems.myai.port.in.router.RouterRequest;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AuditingRouteRequestPortComponentTest {

    private static final RouterCaller ALICE = new RouterCaller(RouterCaller.Kind.USER, "alice");
    private static final Map<String, String> SESSION_ONE = Map.of("x-agent", "line", "x-session", "one",
            "Authorization", "Bearer secret", "x-api-key", "secret");

    private final AuditFixture fixture = new AuditFixture();
    private final RouteRequestPort router = fixture.auditedRouter("Hello");

    @Test
    void recordsNothingWhileTheAuditLogIsOff() throws IOException {
        fixture.settings.save(false);

        fixture.send(router, ALICE, SESSION_ONE, "hi");

        assertThat(fixture.repository.sessions()).isEmpty();
    }

    @Test
    void recordsTheExactBodiesWithoutCredentialsAndWhereTheRequestWent() throws IOException {
        fixture.send(router, ALICE, SESSION_ONE, "hi");

        AuditSession session = onlySession();
        assertThat(session.agent()).isEqualTo("line-agent");
        assertThat(session.clientSessionId()).hasValue("one");
        assertThat(session.caller().isUser("alice")).isTrue();
        assertThat(session.requests()).singleElement().satisfies(request -> {
            assertThat(request.status()).isEqualTo(200);
            assertThat(request.outcome()).isEqualTo(RequestOutcome.COMPLETED);
            assertThat(request.strategy()).hasValue("Main");
            assertThat(request.service()).hasValue("ollama");
            assertThat(request.model()).hasValue("qwen");
        });
        RecordedExchange exchange = fixture.repository.latestExchange(session.id(), 1).orElseThrow();
        assertThat(new String(exchange.requestBody(), StandardCharsets.UTF_8)).isEqualTo("hi");
        assertThat(new String(exchange.responseBody(), StandardCharsets.UTF_8)).isEqualTo("Hello");
        assertThat(exchange.requestHeaders()).containsKeys("x-agent", "x-session").doesNotContainKeys("Authorization", "x-api-key");
    }

    @Test
    void aContinuingRequestReplacesItsThreadAndADivergingOneStartsANewThread() throws IOException {
        Map<String, String> headers = Map.of("x-agent", "line", "x-session", "one");
        fixture.send(router, ALICE, headers, "hi");
        fixture.send(router, ALICE, headers, "hi\nHello\nmore");
        fixture.send(router, ALICE, headers, "summary of hi");

        AuditSession session = onlySession();
        assertThat(session.threads()).hasSize(2);
        assertThat(session.requests()).extracting(request -> request.thread()).containsExactly(1, 1, 2);
        assertThat(new String(fixture.repository.latestExchange(session.id(), 1).orElseThrow().requestBody(),
                StandardCharsets.UTF_8)).isEqualTo("hi\nHello\nmore");
    }

    @Test
    void aThreadNamedByTheAgentDecidesTheThread() throws IOException {
        fixture.send(router, ALICE, Map.of("x-agent", "line", "x-session", "one", "x-thread", "main"), "hi");
        fixture.send(router, ALICE, Map.of("x-agent", "line", "x-session", "one", "x-thread", "sub"), "hi");
        fixture.send(router, ALICE, Map.of("x-agent", "line", "x-session", "one", "x-thread", "main"), "other");

        assertThat(onlySession().requests()).extracting(request -> request.thread()).containsExactly(1, 2, 1);
    }

    @Test
    void sameClientSessionOfAnotherCallerIsAnotherAuditSession() throws IOException {
        fixture.send(router, ALICE, SESSION_ONE, "hi");
        fixture.send(router, new RouterCaller(RouterCaller.Kind.USER, "bob"), SESSION_ONE, "hi");

        assertThat(fixture.repository.sessions()).hasSize(2);
    }

    @Test
    void requestsWithoutSessionGroupByCallerUntilAnIdleGap() throws IOException {
        fixture.send(router, ALICE, Map.of(), "hi");
        fixture.advance(Duration.ofMinutes(29));
        fixture.send(router, ALICE, Map.of(), "hi\nHello\nnext");
        fixture.send(router, RouterCaller.ANONYMOUS, Map.of(), "hi");
        fixture.advance(Duration.ofMinutes(31));
        fixture.send(router, ALICE, Map.of(), "later");

        assertThat(fixture.repository.sessions()).extracting(session -> session.requests().size())
                .containsExactlyInAnyOrder(2, 1, 1);
        assertThat(fixture.repository.sessions()).allSatisfy(session -> assertThat(session.agent()).isEqualTo("fallback-agent"));
    }

    @Test
    void recordsOnlyInferenceRequests() throws IOException {
        router.route(new RouterRequest("GET", "/v1/models", Map.of(), new byte[0], ALICE), fixture.discarding());
        router.route(new RouterRequest("POST", "/v1/messages/count_tokens", Map.of(), new byte[0], ALICE),
                fixture.discarding());
        router.route(new RouterRequest("POST", "/v1/responses", Map.of(), "hi".getBytes(StandardCharsets.UTF_8), ALICE),
                fixture.discarding());

        assertThat(onlySession().requests()).singleElement()
                .satisfies(request -> assertThat(request.path()).isEqualTo("/v1/responses"));
    }

    @Test
    void recordsWhatArrivedBeforeTheClientWentAway() {
        RouteRequestPort aborting = new AuditingRouteRequestPort((request, response) -> {
            OutputStream out = response.start(200, Map.of());
            out.write("Hal".getBytes(StandardCharsets.UTF_8));
            throw new IOException("Broken pipe");
        }, fixture.recorder(), fixture.clock());

        assertThatThrownBy(() -> fixture.send(aborting, ALICE, SESSION_ONE, "hi")).isInstanceOf(IOException.class);

        AuditSession session = onlySession();
        assertThat(session.requests()).singleElement()
                .satisfies(request -> assertThat(request.outcome()).isEqualTo(RequestOutcome.ABORTED));
        assertThat(new String(fixture.repository.latestExchange(session.id(), 1).orElseThrow().responseBody(),
                StandardCharsets.UTF_8)).isEqualTo("Hal");
    }

    @Test
    void recordsAFailedRequestWithoutResponse() {
        RouteRequestPort failing = new AuditingRouteRequestPort((request, response) -> {
            throw new IllegalStateException("boom");
        }, fixture.recorder(), fixture.clock());

        assertThatThrownBy(() -> fixture.send(failing, ALICE, SESSION_ONE, "hi")).isInstanceOf(IllegalStateException.class);

        assertThat(onlySession().requests()).singleElement().satisfies(request -> {
            assertThat(request.outcome()).isEqualTo(RequestOutcome.FAILED);
            assertThat(request.service()).isEqualTo(Optional.empty());
        });
    }

    private AuditSession onlySession() {
        assertThat(fixture.repository.sessions()).hasSize(1);
        return fixture.repository.sessions().getFirst();
    }
}
