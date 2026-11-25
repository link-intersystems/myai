package com.linkintersystems.myai.domain.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AuditSessionTest {

    private static final Instant START = Instant.parse("2026-11-25T10:00:00Z");

    private final AuditSession empty = new AuditSession(new AuditSessionId("agent-1"), "agent", Optional.empty(),
            new AuditCaller(AuditCaller.Kind.USER, "alice"), START);

    @Test
    void addsThreadsOnceAndRequestsInOrder() {
        AuditThread first = empty.newThread(Optional.of("main"));
        AuditSession session = empty.with(first, request(first, 5)).with(first, request(first, 10));

        assertThat(session.threads()).containsExactly(first);
        assertThat(session.threadWithClientId("main")).hasValue(first);
        assertThat(session.newThread(Optional.empty()).number()).isEqualTo(2);
        assertThat(session.lastActivity()).isEqualTo(START.plusSeconds(10));
        assertThat(session.models()).containsExactly("qwen");
    }

    @Test
    void isActiveWithinTheGapAfterItsLastActivity() {
        assertThat(empty.activeWithin(Duration.ofMinutes(30), START.plus(Duration.ofMinutes(30)))).isTrue();
        assertThat(empty.activeWithin(Duration.ofMinutes(30), START.plus(Duration.ofMinutes(31)))).isFalse();
    }

    @Test
    void rejectsARequestOfAnotherThread() {
        AuditThread first = empty.newThread(Optional.empty());

        assertThatThrownBy(() -> empty.with(first, new AuditedRequest(START, Duration.ZERO, 200, RequestOutcome.COMPLETED, 2,
                "/v1/messages", Optional.empty(), Optional.empty(), Optional.empty())))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsSessionIdsThatAreNoSafeFileName() {
        assertThatThrownBy(() -> new AuditSessionId("../x")).isInstanceOf(IllegalArgumentException.class);
    }

    private AuditedRequest request(AuditThread thread, int seconds) {
        return new AuditedRequest(START.plusSeconds(seconds), Duration.ofMillis(3), 200, RequestOutcome.COMPLETED,
                thread.number(), "/v1/messages", Optional.of("Main"), Optional.of("ollama"), Optional.of("qwen"));
    }
}
