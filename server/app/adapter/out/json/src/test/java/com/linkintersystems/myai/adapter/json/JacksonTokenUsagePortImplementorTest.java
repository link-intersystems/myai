package com.linkintersystems.myai.adapter.json;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.throughput.GeneratedTokens;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class JacksonTokenUsagePortImplementorTest {

    private final JacksonTokenUsagePortImplementor usage = new JacksonTokenUsagePortImplementor();

    @Test
    void readsTheOutputTokensOfAnthropicAndOpenAiResponses() {
        assertThat(usage.generatedTokens(bytes("{\"usage\":{\"input_tokens\":7,\"output_tokens\":12}}")))
                .contains(new GeneratedTokens(12, Optional.empty()));
        assertThat(usage.generatedTokens(bytes("{\"usage\":{\"prompt_tokens\":3,\"completion_tokens\":4}}")))
                .contains(new GeneratedTokens(4, Optional.empty()));
        assertThat(usage.generatedTokens(bytes("{\n  \"usage\": {\n    \"output_tokens\": 3\n  }\n}")))
                .contains(new GeneratedTokens(3, Optional.empty()));
    }

    @Test
    void readsTheLastReportedOutputTokensOfStreams() {
        String anthropic = """
                event: message_start
                data: {"type":"message_start","message":{"usage":{"input_tokens":12,"output_tokens":1}}}

                event: message_delta
                data: {"type":"message_delta","usage":{"output_tokens":42}}

                """;
        String openAi = """
                data: {"choices":[{"delta":{"content":"Hi"}}],"usage":null}

                data: {"choices":[],"usage":{"prompt_tokens":3,"completion_tokens":9}}

                data: [DONE]

                """;
        String responses = """
                data: {"type":"response.completed","response":{"usage":{"input_tokens":7,"output_tokens":5}}}

                """;

        assertThat(usage.generatedTokens(bytes(anthropic))).contains(new GeneratedTokens(42, Optional.empty()));
        assertThat(usage.generatedTokens(bytes(openAi))).contains(new GeneratedTokens(9, Optional.empty()));
        assertThat(usage.generatedTokens(bytes(responses))).contains(new GeneratedTokens(5, Optional.empty()));
    }

    @Test
    void readsTheEvalCountAndDurationOfOllamaResponsesAndStreams() {
        String stream = """
                {"message":{"content":"Hi"},"done":false}
                {"done":true,"eval_count":50,"eval_duration":2000000000}
                """;

        assertThat(usage.generatedTokens(bytes(stream))).contains(new GeneratedTokens(50, Optional.of(Duration.ofSeconds(2))));
        assertThat(usage.generatedTokens(bytes("{\"done\":true,\"eval_count\":8}"))).contains(new GeneratedTokens(8, Optional.empty()));
    }

    @Test
    void findsNothingInResponsesWithoutUsage() {
        assertThat(usage.generatedTokens(bytes("{\"data\":[]}"))).isEmpty();
        assertThat(usage.generatedTokens(bytes("not json"))).isEmpty();
    }

    private byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
