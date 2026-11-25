package com.linkintersystems.myai.plugins.agentcodex;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.plugin.api.AgentExchange;
import com.linkintersystems.myai.plugin.api.AgentRequest;
import com.linkintersystems.myai.plugin.api.AgentSupport;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CodexPluginComponentTest {

    private static final String SESSION = "01a21135-f854-7151-806d-94d03b12296a";

    private final AgentSupport support = new CodexPlugin().agentSupports().getFirst();
    private final AgentRequest request = new AgentRequest("/v1/responses", Map.of(
            "originator", "codex_exec",
            "session-id", SESSION,
            "x-codex-window-id", SESSION + ":0",
            "x-codex-turn-metadata", "{\"session_id\":\"" + SESSION + "\",\"turn_id\":\"t-1\",\"agent_name\":\"/root\"}"),
            "{\"input\":\"hi\"}".getBytes(StandardCharsets.UTF_8));

    @Test
    void recognizesCodexAndTakesSessionAndThreadFromItsHeaders() {
        assertThat(support.recognizes(request)).isTrue();
        assertThat(support.sessionIds().sessionId(request)).hasValue(SESSION);
        assertThat(support.threadIds()).hasValueSatisfying(ids -> assertThat(ids.threadId(request)).hasValue(SESSION + ":0"));
    }

    @Test
    void addsTheTurnMetadataToTheConversation() {
        assertThat(support.conversations().extract(new AgentExchange(request)).metadata())
                .containsEntry("turn", "t-1").containsEntry("agent", "/root");
    }

    @Test
    void doesNotRecognizeOtherAgents() {
        assertThat(support.recognizes(new AgentRequest("/v1/responses", Map.of("User-Agent", "OpenAI/JS 5.20.1"),
                new byte[0]))).isFalse();
    }
}
