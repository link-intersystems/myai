package com.linkintersystems.myai.plugins.agentgeneric;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.plugin.api.AgentRequest;
import com.linkintersystems.myai.plugin.api.AgentSupport;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GenericAgentPluginComponentTest {

    private final AgentSupport support = new GenericAgentPlugin().agentSupports().getFirst();

    @Test
    void recognizesEveryRequestAsFallbackWithoutSession() {
        AgentRequest copilot = new AgentRequest("/v1/chat/completions", Map.of("User-Agent", "OpenAI/JS 5.20.1",
                "x-initiator", "user"), new byte[0]);

        assertThat(support.recognizes(copilot)).isTrue();
        assertThat(support.fallback()).isTrue();
        assertThat(support.sessionIds().sessionId(copilot)).isEmpty();
    }
}
