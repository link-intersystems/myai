package com.linkintersystems.myai.plugins.agentsupport;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.plugin.api.AgentRequest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HeaderSessionIdsTest {

    @Test
    void takesTheFirstHeaderThatIsPresentIgnoringCase() {
        HeaderSessionIds ids = new HeaderSessionIds(List.of("x-first", "x-second"));

        assertThat(ids.sessionId(request(Map.of("X-Second", "b")))).hasValue("b");
        assertThat(ids.sessionId(request(Map.of("x-second", "b", "X-FIRST", "a")))).hasValue("a");
        assertThat(ids.sessionId(request(Map.of("x-first", " ")))).isEmpty();
    }

    private AgentRequest request(Map<String, String> headers) {
        return new AgentRequest("/v1/messages", headers, new byte[0]);
    }
}
