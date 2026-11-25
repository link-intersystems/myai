package com.linkintersystems.myai.plugins.agentsupport;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.plugin.api.AgentExchange;
import com.linkintersystems.myai.plugin.api.AgentRequest;
import com.linkintersystems.myai.plugin.api.Conversation;
import com.linkintersystems.myai.plugin.api.Message;
import com.linkintersystems.myai.plugin.api.Part;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ApiFormatConversationsComponentTest {

    private final ApiFormatConversations conversations = new ApiFormatConversations();

    @Test
    void readsAnAnthropicRequestWithToolUseAndItsStreamedAnswer() {
        String request = """
                {"model":"m","system":[{"type":"text","text":"Be brief"}],"messages":[
                 {"role":"user","content":"List files"},
                 {"role":"assistant","content":[{"type":"thinking","thinking":"hm"},{"type":"tool_use","id":"t1","name":"ls","input":{"dir":"."}}]},
                 {"role":"user","content":[{"type":"tool_result","tool_use_id":"t1","content":[{"type":"text","text":"a.txt"}]}]}]}""";
        String response = """
                event: message_start
                data: {"type":"message_start","message":{"model":"qwen","usage":{"input_tokens":12}}}

                event: content_block_start
                data: {"type":"content_block_start","index":0,"content_block":{"type":"text","text":""}}

                event: content_block_delta
                data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"One "}}

                event: content_block_delta
                data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"file"}}

                event: content_block_start
                data: {"type":"content_block_start","index":1,"content_block":{"type":"tool_use","id":"t2","name":"cat"}}

                event: content_block_delta
                data: {"type":"content_block_delta","index":1,"delta":{"type":"input_json_delta","partial_json":"{\\"f\\":1}"}}

                event: message_delta
                data: {"type":"message_delta","usage":{"output_tokens":5}}

                """;

        Conversation conversation = conversations.extract(exchange("/v1/messages", request, response));

        assertThat(conversation.messages()).containsExactly(
                new Message("system", List.of(new Part.Text("Be brief"))),
                new Message("user", List.of(new Part.Text("List files"))),
                new Message("assistant", List.of(new Part.Unknown("thinking", "{\"type\":\"thinking\",\"thinking\":\"hm\"}"),
                        new Part.ToolCall("t1", "ls", "{\"dir\":\".\"}"))),
                new Message("user", List.of(new Part.ToolResult("t1", "a.txt", false))),
                new Message("assistant", List.of(new Part.Text("One file"), new Part.ToolCall("t2", "cat", "{\"f\":1}"))));
        assertThat(conversation.metadata()).containsEntry("model", "qwen").containsEntry("input tokens", "12")
                .containsEntry("output tokens", "5");
    }

    @Test
    void readsAnOpenAiChatRequestAndItsStreamedToolCall() {
        String request = """
                {"model":"m","messages":[{"role":"system","content":"sys"},{"role":"user","content":[{"type":"text","text":"hi"}]},
                 {"role":"assistant","content":null,"tool_calls":[{"id":"c1","function":{"name":"read","arguments":"{}"}}]},
                 {"role":"tool","tool_call_id":"c1","content":"done"}]}""";
        String response = """
                data: {"model":"qwen","choices":[{"delta":{"content":"Ok"}}]}

                data: {"choices":[{"delta":{"tool_calls":[{"index":0,"id":"c2","function":{"name":"write","arguments":"{\\"a\\""}}]}}]}

                data: {"choices":[{"delta":{"tool_calls":[{"index":0,"function":{"arguments":":1}"}}]}}],"usage":{"prompt_tokens":3,"completion_tokens":4}}

                data: [DONE]

                """;

        Conversation conversation = conversations.extract(exchange("/v1/chat/completions", request, response));

        assertThat(conversation.messages()).containsExactly(
                new Message("system", List.of(new Part.Text("sys"))),
                new Message("user", List.of(new Part.Text("hi"))),
                new Message("assistant", List.of(new Part.ToolCall("c1", "read", "{}"))),
                new Message("tool", List.of(new Part.ToolResult("c1", "done", false))),
                new Message("assistant", List.of(new Part.Text("Ok"), new Part.ToolCall("c2", "write", "{\"a\":1}"))));
        assertThat(conversation.metadata()).containsEntry("model", "qwen").containsEntry("input tokens", "3")
                .containsEntry("output tokens", "4");
    }

    @Test
    void readsAnOpenAiChatAnswerThatIsNotStreamed() {
        String response = """
                {"model":"qwen","choices":[{"message":{"role":"assistant","content":"Hello"}}],"usage":{"prompt_tokens":1,"completion_tokens":2}}""";

        Conversation conversation = conversations.extract(
                exchange("/v1/chat/completions", "{\"messages\":[{\"role\":\"user\",\"content\":\"hi\"}]}", response));

        assertThat(conversation.messages()).last().isEqualTo(new Message("assistant", List.of(new Part.Text("Hello"))));
        assertThat(conversation.metadata()).containsEntry("output tokens", "2");
    }

    @Test
    void readsAResponsesRequestAndTheCompletedResponseOfItsStream() {
        String request = """
                {"model":"m","instructions":"You are Codex","input":[
                 {"type":"message","role":"user","content":[{"type":"input_text","text":"fix it"}]},
                 {"type":"function_call","call_id":"f1","name":"shell","arguments":"{\\"cmd\\":\\"ls\\"}"},
                 {"type":"function_call_output","call_id":"f1","output":"a.txt"},
                 {"type":"reasoning","summary":[]}]}""";
        String response = """
                event: response.output_text.delta
                data: {"type":"response.output_text.delta","delta":"Fix"}

                event: response.completed
                data: {"type":"response.completed","response":{"model":"qwen","output":[{"type":"message","role":"assistant","content":[{"type":"output_text","text":"Fixed"}]}],"usage":{"input_tokens":7,"output_tokens":1}}}

                """;

        Conversation conversation = conversations.extract(exchange("/v1/responses", request, response));

        assertThat(conversation.messages()).containsExactly(
                new Message("system", List.of(new Part.Text("You are Codex"))),
                new Message("user", List.of(new Part.Text("fix it"))),
                new Message("assistant", List.of(new Part.ToolCall("f1", "shell", "{\"cmd\":\"ls\"}"))),
                new Message("tool", List.of(new Part.ToolResult("f1", "a.txt", false))),
                new Message("assistant", List.of(new Part.Unknown("reasoning", "{\"type\":\"reasoning\",\"summary\":[]}"))),
                new Message("assistant", List.of(new Part.Text("Fixed"))));
        assertThat(conversation.metadata()).containsEntry("input tokens", "7");
    }

    @Test
    void readsTheTextDeltasOfAResponsesStreamThatDidNotComplete() {
        String response = """
                event: response.output_text.delta
                data: {"type":"response.output_text.delta","delta":"Hal"}

                event: response.output_text.delta
                data: {"type":"response.output_text.delta","delta":"f"}

                """;

        Conversation conversation = conversations.extract(exchange("/v1/responses", "{\"input\":\"hi\"}", response));

        assertThat(conversation.messages()).containsExactly(new Message("user", List.of(new Part.Text("hi"))),
                new Message("assistant", List.of(new Part.Text("Half"))));
    }

    @Test
    void returnsAnEmptyConversationForOtherPathsAndOnlyTheRequestWithoutResponse() {
        assertThat(conversations.extract(exchange("/v1/models", "", ""))).isEqualTo(Conversation.EMPTY);
        assertThat(conversations.extract(new AgentExchange(new AgentRequest("/v1/messages", Map.of(),
                "{\"messages\":[{\"role\":\"user\",\"content\":\"hi\"}]}".getBytes(StandardCharsets.UTF_8)))).messages())
                .containsExactly(new Message("user", List.of(new Part.Text("hi"))));
    }

    @Test
    void toleratesBodiesThatAreNoJson() {
        assertThat(conversations.extract(exchange("/v1/messages", "not json", "<html>")).messages()).isEmpty();
    }

    private AgentExchange exchange(String path, String request, String response) {
        return new AgentExchange(new AgentRequest(path, Map.of(), request.getBytes(StandardCharsets.UTF_8)),
                response.getBytes(StandardCharsets.UTF_8));
    }
}
