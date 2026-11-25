package com.linkintersystems.myai.plugins.agentclaudecode;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.plugin.api.AgentRequest;
import com.linkintersystems.myai.plugin.api.AgentSupport;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ClaudeCodePluginComponentTest {

    private final AgentSupport support = new ClaudeCodePlugin().agentSupports().getFirst();

    @Test
    void recognizesClaudeCodeByItsSessionHeaderAndTakesTheSessionFromIt() {
        AgentRequest request = request(Map.of("X-Claude-Code-Session-Id", "3052348e-ea59-462a-bfdd-03505576e77c"));

        assertThat(support.recognizes(request)).isTrue();
        assertThat(support.sessionIds().sessionId(request)).hasValue("3052348e-ea59-462a-bfdd-03505576e77c");
        assertThat(support.id().value()).isEqualTo("claude-code");
    }

    @Test
    void recognizesClaudeCodeWithoutSessionByItsUserAgentOnly() {
        assertThat(support.recognizes(request(Map.of("User-Agent", "claude-cli/2.1.0 (external, cli)")))).isTrue();
        assertThat(support.recognizes(request(Map.of("User-Agent", "opencode/1.19.6")))).isFalse();
    }

    private AgentRequest request(Map<String, String> headers) {
        return new AgentRequest("/v1/messages", headers, new byte[0]);
    }
}
