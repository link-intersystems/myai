package com.linkintersystems.myai.adapter.translation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.port.out.router.ApiTranslationPort;
import com.linkintersystems.myai.port.out.router.UpstreamResponse;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.util.Map;
import java.util.Objects;

public final class JacksonApiTranslationPortImplementor implements ApiTranslationPort {

    private static final Map<String, String> JSON = Map.of("Content-Type", "application/json");
    private static final Map<String, String> EVENT_STREAM = Map.of("Content-Type", "text/event-stream", "Cache-Control", "no-cache");

    private final Clock clock;
    private final ObjectMapper json = new ObjectMapper();

    public JacksonApiTranslationPortImplementor(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public byte[] request(ApiFlavor client, ApiFlavor service, byte[] body) {
        JsonNode request = read(body);
        JsonNode translated = client == ApiFlavor.ANTHROPIC ? new AnthropicToOpenAiRequest().convert(request)
                : new OpenAiToAnthropicRequest().convert(request);
        return bytes(translated);
    }

    @Override
    public UpstreamResponse response(ApiFlavor client, ApiFlavor service, UpstreamResponse clientResponse) {
        Objects.requireNonNull(clientResponse, "clientResponse");
        return (status, headers) -> {
            if (status >= 400) {
                return new ConvertingOutputStream(body -> new ErrorBodies().convert(client, status, body),
                        clientResponse.start(status, JSON));
            }
            if (isEventStream(headers)) {
                OutputStream out = clientResponse.start(status, EVENT_STREAM);
                return new LineSplittingOutputStream(streamTranslation(client, out), out);
            }
            return new ConvertingOutputStream(body -> responseBody(client, body), clientResponse.start(status, JSON));
        };
    }

    private StreamTranslation streamTranslation(ApiFlavor client, OutputStream out) {
        return client == ApiFlavor.ANTHROPIC ? new OpenAiToAnthropicStream(out) : new AnthropicToOpenAiStream(out, now());
    }

    private byte[] responseBody(ApiFlavor client, byte[] body) {
        JsonNode response = read(body);
        return bytes(client == ApiFlavor.ANTHROPIC ? new OpenAiToAnthropicResponse().convert(response)
                : new AnthropicToOpenAiResponse().convert(response, now()));
    }

    private boolean isEventStream(Map<String, String> headers) {
        return headers.entrySet().stream().anyMatch(header -> header.getKey().equalsIgnoreCase("content-type")
                && header.getValue().toLowerCase().contains("text/event-stream"));
    }

    private long now() {
        return clock.instant().getEpochSecond();
    }

    private JsonNode read(byte[] body) {
        try {
            JsonNode node = json.readTree(body);
            if (node == null || !node.isObject()) {
                throw new IllegalArgumentException("The body is no JSON object");
            }
            return node;
        } catch (IOException e) {
            throw new UncheckedIOException("The body is no JSON", e);
        }
    }

    private byte[] bytes(JsonNode node) {
        try {
            return json.writeValueAsBytes(node);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write JSON", e);
        }
    }
}
