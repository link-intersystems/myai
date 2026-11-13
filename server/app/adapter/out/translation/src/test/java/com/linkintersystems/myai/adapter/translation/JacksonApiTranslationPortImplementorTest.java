package com.linkintersystems.myai.adapter.translation;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.port.out.router.UpstreamResponse;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JacksonApiTranslationPortImplementorTest {

    private final JacksonApiTranslationPortImplementor translation =
            new JacksonApiTranslationPortImplementor(Clock.fixed(Instant.ofEpochSecond(1700000000), ZoneOffset.UTC));
    private final ObjectMapper json = new ObjectMapper();
    private final ByteArrayOutputStream client = new ByteArrayOutputStream();
    private final List<Integer> statuses = new ArrayList<>();
    private final List<Map<String, String>> headers = new ArrayList<>();

    @Test
    void translatesAnAnthropicRequestWithToolsIntoAnOpenAiRequest() throws IOException {
        JsonNode openAi = read(translation.request(ApiFlavor.ANTHROPIC, ApiFlavor.OPENAI, bytes("""
                {"model":"qwen3","max_tokens":1024,"stream":true,"stop_sequences":["END"],
                 "system":[{"type":"text","text":"You are Claude Code."}],
                 "tools":[{"name":"Read","description":"Reads a file","input_schema":{"type":"object","properties":{"path":{"type":"string"}}}}],
                 "tool_choice":{"type":"auto"},
                 "messages":[
                  {"role":"user","content":[{"type":"text","text":"Read pom.xml"},
                                            {"type":"image","source":{"type":"base64","media_type":"image/png","data":"AAAA"}}]},
                  {"role":"assistant","content":[{"type":"thinking","thinking":"hm"},{"type":"text","text":"Reading."},
                                                 {"type":"tool_use","id":"toolu_1","name":"Read","input":{"path":"pom.xml"}}]},
                  {"role":"user","content":[{"type":"tool_result","tool_use_id":"toolu_1","content":[{"type":"text","text":"<project/>"}]},
                                            {"type":"text","text":"Explain it"}]}]}
                """)));

        assertThat(openAi.path("model").asText()).isEqualTo("qwen3");
        assertThat(openAi.path("max_tokens").asInt()).isEqualTo(1024);
        assertThat(openAi.path("stream_options").path("include_usage").asBoolean()).isTrue();
        assertThat(openAi.path("stop").toString()).isEqualTo("[\"END\"]");
        assertThat(openAi.path("tool_choice").asText()).isEqualTo("auto");
        assertThat(openAi.path("tools").path(0).toString())
                .isEqualTo("{\"type\":\"function\",\"function\":{\"name\":\"Read\",\"description\":\"Reads a file\","
                        + "\"parameters\":{\"type\":\"object\",\"properties\":{\"path\":{\"type\":\"string\"}}}}}");
        JsonNode messages = openAi.path("messages");
        assertThat(messages.path(0).toString()).isEqualTo("{\"role\":\"system\",\"content\":\"You are Claude Code.\"}");
        assertThat(messages.path(1).path("content").toString()).isEqualTo(
                "[{\"type\":\"text\",\"text\":\"Read pom.xml\"},{\"type\":\"image_url\",\"image_url\":{\"url\":\"data:image/png;base64,AAAA\"}}]");
        assertThat(messages.path(2).toString()).isEqualTo("{\"role\":\"assistant\",\"content\":\"Reading.\",\"tool_calls\":"
                + "[{\"id\":\"toolu_1\",\"type\":\"function\",\"function\":{\"name\":\"Read\",\"arguments\":\"{\\\"path\\\":\\\"pom.xml\\\"}\"}}]}");
        assertThat(messages.path(3).toString()).isEqualTo("{\"role\":\"tool\",\"tool_call_id\":\"toolu_1\",\"content\":\"<project/>\"}");
        assertThat(messages.path(4).toString()).isEqualTo("{\"role\":\"user\",\"content\":[{\"type\":\"text\",\"text\":\"Explain it\"}]}");
        assertThat(messages.size()).isEqualTo(5);
    }

    @Test
    void translatesAnOpenAiRequestWithToolsIntoAnAnthropicRequest() throws IOException {
        JsonNode anthropic = read(translation.request(ApiFlavor.OPENAI, ApiFlavor.ANTHROPIC, bytes("""
                {"model":"m","stop":"END","tool_choice":"required",
                 "tools":[{"type":"function","function":{"name":"Read","parameters":{"type":"object"}}}],
                 "messages":[{"role":"system","content":"Be brief."},{"role":"user","content":"Read it"},
                  {"role":"assistant","content":null,"tool_calls":[{"id":"c1","type":"function","function":{"name":"Read","arguments":"{\\"path\\":\\"a\\"}"}}]},
                  {"role":"tool","tool_call_id":"c1","content":"text of a"}]}
                """)));

        assertThat(anthropic.path("max_tokens").asInt()).isEqualTo(4096);
        assertThat(anthropic.path("system").asText()).isEqualTo("Be brief.");
        assertThat(anthropic.path("stop_sequences").toString()).isEqualTo("[\"END\"]");
        assertThat(anthropic.path("tool_choice").toString()).isEqualTo("{\"type\":\"any\"}");
        assertThat(anthropic.path("tools").path(0).toString()).isEqualTo("{\"name\":\"Read\",\"input_schema\":{\"type\":\"object\"}}");
        assertThat(anthropic.path("messages").toString()).isEqualTo("[{\"role\":\"user\",\"content\":[{\"type\":\"text\",\"text\":\"Read it\"}]},"
                + "{\"role\":\"assistant\",\"content\":[{\"type\":\"tool_use\",\"id\":\"c1\",\"name\":\"Read\",\"input\":{\"path\":\"a\"}}]},"
                + "{\"role\":\"user\",\"content\":[{\"type\":\"tool_result\",\"tool_use_id\":\"c1\",\"content\":\"text of a\"}]}]");
    }

    @Test
    void translatesAnOpenAiAnswerWithAToolCallIntoAnAnthropicMessage() throws IOException {
        respond(ApiFlavor.ANTHROPIC, ApiFlavor.OPENAI, 200, "application/json", List.of("""
                {"id":"x1","model":"qwen3","choices":[{"index":0,"finish_reason":"tool_calls","message":{"role":"assistant",
                 "content":"Let me look.","tool_calls":[{"id":"c1","type":"function","function":{"name":"Read","arguments":"{\\"path\\":\\"a\\"}"}}]}}],
                 "usage":{"prompt_tokens":12,"completion_tokens":5}}"""));

        assertThat(read(client.toByteArray()).toString()).isEqualTo("{\"id\":\"msg_x1\",\"type\":\"message\",\"role\":\"assistant\",\"model\":\"qwen3\","
                + "\"content\":[{\"type\":\"text\",\"text\":\"Let me look.\"},{\"type\":\"tool_use\",\"id\":\"c1\",\"name\":\"Read\",\"input\":{\"path\":\"a\"}}],"
                + "\"stop_reason\":\"tool_use\",\"stop_sequence\":null,\"usage\":{\"input_tokens\":12,\"output_tokens\":5}}");
        assertThat(headers.getFirst()).containsEntry("Content-Type", "application/json");
    }

    @Test
    void translatesAnAnthropicAnswerIntoAnOpenAiCompletion() throws IOException {
        respond(ApiFlavor.OPENAI, ApiFlavor.ANTHROPIC, 200, "application/json", List.of("""
                {"id":"msg_1","model":"claude","content":[{"type":"text","text":"Hi"}],"stop_reason":"max_tokens",
                 "usage":{"input_tokens":3,"output_tokens":4}}"""));

        assertThat(read(client.toByteArray()).toString()).isEqualTo("{\"id\":\"chatcmpl-msg_1\",\"object\":\"chat.completion\",\"created\":1700000000,"
                + "\"model\":\"claude\",\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\",\"content\":\"Hi\"},\"finish_reason\":\"length\"}],"
                + "\"usage\":{\"prompt_tokens\":3,\"completion_tokens\":4,\"total_tokens\":7}}");
    }

    @Test
    void streamsOpenAiChunksAsAnthropicEventsEvenWhenLinesArriveInPieces() throws IOException {
        String stream = """
                data: {"id":"x1","model":"qwen3","choices":[{"index":0,"delta":{"role":"assistant","content":""}}]}

                data: {"id":"x1","model":"qwen3","choices":[{"index":0,"delta":{"content":"Hel"}}]}

                data: {"id":"x1","model":"qwen3","choices":[{"index":0,"delta":{"content":"lo"}}]}

                data: {"id":"x1","model":"qwen3","choices":[{"index":0,"delta":{"tool_calls":[{"index":0,"id":"c1","type":"function","function":{"name":"Read","arguments":""}}]}}]}

                data: {"id":"x1","model":"qwen3","choices":[{"index":0,"delta":{"tool_calls":[{"index":0,"function":{"arguments":"{\\"pa"}}]}}]}

                data: {"id":"x1","model":"qwen3","choices":[{"index":0,"delta":{"tool_calls":[{"index":0,"function":{"arguments":"th\\":\\"a\\"}"}}]}}]}

                data: {"id":"x1","model":"qwen3","choices":[{"index":0,"delta":{},"finish_reason":"tool_calls"}]}

                data: {"id":"x1","model":"qwen3","choices":[],"usage":{"prompt_tokens":9,"completion_tokens":7}}

                data: [DONE]

                """;
        respond(ApiFlavor.ANTHROPIC, ApiFlavor.OPENAI, 200, "text/event-stream", pieces(stream, 7));

        List<JsonNode> events = events(client.toString(StandardCharsets.UTF_8));
        assertThat(events).extracting(event -> event.path("type").asText()).containsExactly("message_start",
                "content_block_start", "content_block_delta", "content_block_delta", "content_block_stop",
                "content_block_start", "content_block_delta", "content_block_delta", "content_block_stop",
                "message_delta", "message_stop");
        assertThat(events.get(1).path("content_block").path("type").asText()).isEqualTo("text");
        assertThat(events.get(2).path("delta").path("text").asText() + events.get(3).path("delta").path("text").asText()).isEqualTo("Hello");
        assertThat(events.get(5).path("index").asInt()).isEqualTo(1);
        assertThat(events.get(5).path("content_block").toString()).isEqualTo("{\"type\":\"tool_use\",\"id\":\"c1\",\"name\":\"Read\",\"input\":{}}");
        assertThat(events.get(6).path("delta").path("partial_json").asText() + events.get(7).path("delta").path("partial_json").asText())
                .isEqualTo("{\"path\":\"a\"}");
        assertThat(events.get(9).toString()).isEqualTo("{\"type\":\"message_delta\",\"delta\":{\"stop_reason\":\"tool_use\",\"stop_sequence\":null},"
                + "\"usage\":{\"output_tokens\":7}}");
        assertThat(headers.getFirst()).containsEntry("Content-Type", "text/event-stream");
    }

    @Test
    void endsTheAnthropicStreamEvenWhenTheServiceSendsNoDone() throws IOException {
        respond(ApiFlavor.ANTHROPIC, ApiFlavor.OPENAI, 200, "text/event-stream",
                List.of("data: {\"id\":\"x\",\"choices\":[{\"delta\":{\"content\":\"Hi\"},\"finish_reason\":\"stop\"}]}\n\n"));

        assertThat(events(client.toString(StandardCharsets.UTF_8))).extracting(event -> event.path("type").asText())
                .endsWith("content_block_stop", "message_delta", "message_stop");
    }

    @Test
    void streamsAnthropicEventsAsOpenAiChunks() throws IOException {
        String stream = """
                event: message_start
                data: {"type":"message_start","message":{"id":"msg_1","model":"claude","usage":{"input_tokens":5}}}

                event: content_block_start
                data: {"type":"content_block_start","index":0,"content_block":{"type":"text","text":""}}

                event: content_block_delta
                data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"Hi"}}

                event: content_block_start
                data: {"type":"content_block_start","index":1,"content_block":{"type":"tool_use","id":"t1","name":"Read","input":{}}}

                event: content_block_delta
                data: {"type":"content_block_delta","index":1,"delta":{"type":"input_json_delta","partial_json":"{}"}}

                event: message_delta
                data: {"type":"message_delta","delta":{"stop_reason":"tool_use"},"usage":{"output_tokens":3}}

                event: message_stop
                data: {"type":"message_stop"}

                """;
        respond(ApiFlavor.OPENAI, ApiFlavor.ANTHROPIC, 200, "text/event-stream", pieces(stream, 11));

        String chunks = client.toString(StandardCharsets.UTF_8);
        assertThat(chunks).endsWith("data: [DONE]\n\n");
        List<JsonNode> data = events(chunks.replace("data: [DONE]\n\n", ""));
        assertThat(data).extracting(chunk -> chunk.path("choices").path(0).path("delta").toString()).containsExactly(
                "{\"role\":\"assistant\",\"content\":\"\"}", "{\"content\":\"Hi\"}",
                "{\"tool_calls\":[{\"index\":0,\"id\":\"t1\",\"type\":\"function\",\"function\":{\"name\":\"Read\",\"arguments\":\"\"}}]}",
                "{\"tool_calls\":[{\"index\":0,\"function\":{\"arguments\":\"{}\"}}]}", "{}");
        assertThat(data.getLast().path("choices").path(0).path("finish_reason").asText()).isEqualTo("tool_calls");
        assertThat(data.getLast().path("usage").path("total_tokens").asInt()).isEqualTo(8);
    }

    @Test
    void answersErrorsOfTheServiceInTheClientsApi() throws IOException {
        respond(ApiFlavor.ANTHROPIC, ApiFlavor.OPENAI, 404, "application/json",
                List.of("{\"error\":{\"message\":\"model 'x' not found\",\"type\":\"not_found\"}}"));

        assertThat(statuses).containsExactly(404);
        assertThat(client.toString(StandardCharsets.UTF_8))
                .isEqualTo("{\"type\":\"error\",\"error\":{\"type\":\"invalid_request_error\",\"message\":\"model 'x' not found\"}}");
    }

    private void respond(ApiFlavor clientApi, ApiFlavor serviceApi, int status, String contentType, List<String> pieces)
            throws IOException {
        UpstreamResponse clientResponse = (code, responseHeaders) -> {
            statuses.add(code);
            headers.add(responseHeaders);
            return client;
        };
        try (OutputStream out = translation.response(clientApi, serviceApi, clientResponse).start(status, Map.of("content-type", contentType))) {
            for (String piece : pieces) {
                out.write(piece.getBytes(StandardCharsets.UTF_8));
                out.flush();
            }
        }
    }

    private List<String> pieces(String text, int size) {
        List<String> pieces = new ArrayList<>();
        for (int start = 0; start < text.length(); start += size) {
            pieces.add(text.substring(start, Math.min(text.length(), start + size)));
        }
        return pieces;
    }

    private List<JsonNode> events(String stream) {
        return stream.lines().filter(line -> line.startsWith("data: ")).map(line -> read(bytes(line.substring(6)))).toList();
    }

    private JsonNode read(byte[] body) {
        try {
            return json.readTree(body);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
