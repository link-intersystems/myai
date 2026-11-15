package com.linkintersystems.myai.testing.httpstub;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

record ResponseHead(int status, Map<String, String> headers) {

    ResponseHead {
        headers = Map.copyOf(Objects.requireNonNull(headers, "headers"));
    }

    Map<String, String> headersWith(String name, String value) {
        Map<String, String> changed = new LinkedHashMap<>(headers);
        changed.put(Objects.requireNonNull(name, "name"), Objects.requireNonNull(value, "value"));
        return changed;
    }

    void writeTo(OutputStream output, String framing) throws IOException {
        StringBuilder head = new StringBuilder("HTTP/1.1 ").append(status).append(" Stub\r\n");
        headers.forEach((name, value) -> head.append(name).append(": ").append(value).append("\r\n"));
        head.append(framing).append("\r\nConnection: close\r\n\r\n");
        output.write(head.toString().getBytes(StandardCharsets.ISO_8859_1));
    }
}
