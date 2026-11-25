package com.linkintersystems.myai.plugins.agentopencode;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.plugin.api.AgentRequest;
import com.linkintersystems.myai.plugin.api.AgentSupport;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OpenCodePluginComponentTest {

    private final AgentSupport support = new OpenCodePlugin().agentSupports().getFirst();

    @Test
    void recognizesOpenCodeAndTakesTheSessionFromItsHeader() {
        AgentRequest request = request(Map.of("User-Agent", "opencode/1.19.6 ai-sdk/provider-utils/4.0.23 runtime/bun/1.4.4",
                "x-opencode-session-id", "ses_deeccd473ffe5CRJctQb0Cfv3F", "x-session-id", "ses_deeccd473ffe5CRJctQb0Cfv3F"));

        assertThat(support.recognizes(request)).isTrue();
        assertThat(support.sessionIds().sessionId(request)).hasValue("ses_deeccd473ffe5CRJctQb0Cfv3F");
    }

    @Test
    void doesNotRecognizeOtherAgents() {
        assertThat(support.recognizes(request(Map.of("User-Agent", "OpenAI/JS 5.20.1")))).isFalse();
    }

    private AgentRequest request(Map<String, String> headers) {
        return new AgentRequest("/v1/chat/completions", headers, new byte[0]);
    }
}
