package com.linkintersystems.router;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;

/** Error answers in the router's {@code {"error": {"type", "message"}}} shape. */
final class Errors {
    private Errors() {
    }

    static Map<String, Object> body(String type, String message) {
        return Map.of("error", Map.of("type", type, "message", message));
    }

    static void write(HttpServletResponse response, ObjectMapper mapper, int status, String type, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        mapper.writeValue(response.getOutputStream(), body(type, message));
    }
}
