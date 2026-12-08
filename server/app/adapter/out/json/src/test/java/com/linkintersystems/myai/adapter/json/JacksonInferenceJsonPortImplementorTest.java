package com.linkintersystems.myai.adapter.json;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.Effort;
import com.linkintersystems.myai.plugin.api.RequestKind;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class JacksonInferenceJsonPortImplementorTest {

    private final JacksonInferenceJsonPortImplementor json = new JacksonInferenceJsonPortImplementor();

    @Test
    void readsTheModelAndTheLatestUserTextOfAnthropicAndOpenAiRequests() {
        byte[] anthropic = bytes("{\"model\":\"claude\",\"system\":\"s\",\"messages\":[{\"role\":\"user\",\"content\":\"old\"},"
                + "{\"role\":\"assistant\",\"content\":\"a\"},{\"role\":\"user\",\"content\":[{\"type\":\"text\",\"text\":\"fix\"},"
                + "{\"type\":\"image\"},{\"type\":\"text\",\"text\":\"the bug\"}]}]}");
        byte[] openAi = bytes("{\"model\":\"gpt\",\"messages\":[{\"role\":\"system\",\"content\":\"s\"},{\"role\":\"user\",\"content\":\"hi\"}]}");

        assertThat(json.model(anthropic)).contains("claude");
        assertThat(json.routingText(RequestKind.MESSAGES, anthropic)).isEqualTo("fix\nthe bug");
        assertThat(json.routingText(RequestKind.CHAT_COMPLETIONS, openAi)).isEqualTo("hi");
    }

    @Test
    void keepsTheEndOfLongTextAndFallsBackToTheRecentMessagesWithoutUserText() {
        String longText = "x".repeat(3000) + "END";
        byte[] tooLong = bytes("{\"messages\":[{\"role\":\"user\",\"content\":\"" + longText + "\"}]}");
        byte[] toolResultsOnly = bytes("{\"messages\":[{\"role\":\"assistant\",\"content\":\"plan\"},"
                + "{\"role\":\"user\",\"content\":[{\"type\":\"tool_result\"}]}]}");

        assertThat(json.routingText(RequestKind.MESSAGES, tooLong)).hasSize(2000).endsWith("END");
        assertThat(json.routingText(RequestKind.MESSAGES, toolResultsOnly)).isEqualTo("plan");
    }

    @Test
    void replacesOnlyTheModel() {
        String replaced = text(json.withModel(bytes("{\"model\":\"a\",\"stream\":true,\"messages\":[]}"), "qwen3"));

        assertThat(replaced).isEqualTo("{\"model\":\"qwen3\",\"stream\":true,\"messages\":[]}");
    }

    @Test
    void setsTheEffortInTheOutputConfigOfAnthropicRequestsKeepingItsOtherFields() {
        String fresh = text(json.withEffort(ApiFlavor.ANTHROPIC, bytes("{\"model\":\"a\"}"), Effort.MAX));
        String replaced = text(json.withEffort(ApiFlavor.ANTHROPIC,
                bytes("{\"model\":\"a\",\"output_config\":{\"effort\":\"low\",\"format\":{\"type\":\"json_schema\"}}}"), Effort.HIGH));

        assertThat(fresh).isEqualTo("{\"model\":\"a\",\"output_config\":{\"effort\":\"max\"}}");
        assertThat(replaced).isEqualTo("{\"model\":\"a\",\"output_config\":{\"effort\":\"high\",\"format\":{\"type\":\"json_schema\"}}}");
    }

    @Test
    void setsTheReasoningEffortOfOpenAiRequestsWithMaxAsHigh() {
        assertThat(text(json.withEffort(ApiFlavor.OPENAI, bytes("{\"model\":\"a\",\"reasoning_effort\":\"high\"}"), Effort.LOW)))
                .isEqualTo("{\"model\":\"a\",\"reasoning_effort\":\"low\"}");
        assertThat(text(json.withEffort(ApiFlavor.OPENAI, bytes("{\"model\":\"a\"}"), Effort.MAX)))
                .isEqualTo("{\"model\":\"a\",\"reasoning_effort\":\"high\"}");
    }

    @Test
    void disablesThinkingOfAnthropicRequestsAndDropsTheirEffort() {
        String fresh = text(json.withEffort(ApiFlavor.ANTHROPIC, bytes("{\"model\":\"a\"}"), Effort.OFF));
        String replaced = text(json.withEffort(ApiFlavor.ANTHROPIC, bytes("{\"model\":\"a\",\"thinking\":{\"type\":\"adaptive\"},"
                + "\"output_config\":{\"effort\":\"high\",\"format\":{\"type\":\"json_schema\"}}}"), Effort.OFF));
        String effortOnly = text(json.withEffort(ApiFlavor.ANTHROPIC, bytes("{\"model\":\"a\",\"output_config\":{\"effort\":\"low\"}}"), Effort.OFF));

        assertThat(fresh).isEqualTo("{\"model\":\"a\",\"thinking\":{\"type\":\"disabled\"}}");
        assertThat(replaced).isEqualTo("{\"model\":\"a\",\"thinking\":{\"type\":\"disabled\"},\"output_config\":{\"format\":{\"type\":\"json_schema\"}}}");
        assertThat(effortOnly).isEqualTo("{\"model\":\"a\",\"thinking\":{\"type\":\"disabled\"}}");
    }

    @Test
    void disablesThinkingOfOpenAiRequestsForReasoningEffortAndChatTemplates() {
        String fresh = text(json.withEffort(ApiFlavor.OPENAI, bytes("{\"model\":\"a\"}"), Effort.OFF));
        String kept = text(json.withEffort(ApiFlavor.OPENAI,
                bytes("{\"model\":\"a\",\"reasoning_effort\":\"high\",\"chat_template_kwargs\":{\"enable_thinking\":true,\"x\":1}}"), Effort.OFF));

        assertThat(fresh).isEqualTo("{\"model\":\"a\",\"reasoning_effort\":\"none\",\"chat_template_kwargs\":{\"enable_thinking\":false}}");
        assertThat(kept).isEqualTo("{\"model\":\"a\",\"reasoning_effort\":\"none\",\"chat_template_kwargs\":{\"enable_thinking\":false,\"x\":1}}");
    }

    @Test
    void leavesBodiesThatAreNoJsonObjectAlone() {
        assertThat(json.model(bytes("not json"))).isEmpty();
        assertThat(json.withModel(bytes("[1]"), "m")).isEqualTo(bytes("[1]"));
        assertThat(json.withEffort(ApiFlavor.OPENAI, bytes("[1]"), Effort.LOW)).isEqualTo(bytes("[1]"));
        assertThat(json.routingText(RequestKind.MESSAGES, new byte[0])).isEmpty();
    }

    @Test
    void writesAnthropicModelListsAsOnePage() {
        assertThat(text(json.modelList(ApiFlavor.ANTHROPIC, List.of("fast", "coding")))).isEqualTo("{\"data\":["
                + "{\"type\":\"model\",\"id\":\"fast\",\"display_name\":\"fast\",\"created_at\":\"1970-01-01T00:00:00Z\"},"
                + "{\"type\":\"model\",\"id\":\"coding\",\"display_name\":\"coding\",\"created_at\":\"1970-01-01T00:00:00Z\"}],"
                + "\"has_more\":false,\"first_id\":\"fast\",\"last_id\":\"coding\"}");
        assertThat(text(json.modelList(ApiFlavor.ANTHROPIC, List.of())))
                .isEqualTo("{\"data\":[],\"has_more\":false,\"first_id\":null,\"last_id\":null}");
    }

    @Test
    void writesModelListsAndErrorsInTheClientsApi() {
        assertThat(text(json.modelList(ApiFlavor.OPENAI, List.of("fast"))))
                .isEqualTo("{\"object\":\"list\",\"data\":[{\"id\":\"fast\",\"object\":\"model\",\"owned_by\":\"myai\"}]}");
        assertThat(text(json.error(RequestKind.MESSAGES, 503, "down")))
                .isEqualTo("{\"type\":\"error\",\"error\":{\"type\":\"api_error\",\"message\":\"down\"}}");
        assertThat(text(json.error(RequestKind.CHAT_COMPLETIONS, 400, "bad")))
                .isEqualTo("{\"error\":{\"message\":\"bad\",\"type\":\"invalid_request_error\",\"code\":400}}");
    }

    private byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private String text(byte[] bytes) {
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
