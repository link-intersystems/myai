package com.linkintersystems.myai.adapter.translation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.linkintersystems.myai.plugin.api.ApiFlavor;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

final class ErrorBodies {

    private final ObjectMapper json = new ObjectMapper();

    byte[] convert(ApiFlavor client, int status, byte[] upstream) {
        String message = messageOf(upstream);
        ObjectNode error = json.createObjectNode();
        if (client == ApiFlavor.ANTHROPIC) {
            error.put("type", "error").putObject("error").put("type", status >= 500 ? "api_error" : "invalid_request_error")
                    .put("message", message);
        } else {
            error.putObject("error").put("message", message).put("type", status >= 500 ? "server_error" : "invalid_request_error")
                    .put("code", status);
        }
        return error.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String messageOf(byte[] upstream) {
        String text = new String(upstream, StandardCharsets.UTF_8);
        try {
            JsonNode body = json.readTree(upstream);
            JsonNode error = body == null ? null : body.path("error");
            if (error != null && error.isObject() && error.hasNonNull("message")) {
                return error.path("message").asText();
            }
            if (error != null && error.isTextual()) {
                return error.asText();
            }
        } catch (IOException e) {
            return text;
        }
        return text;
    }
}
