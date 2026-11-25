package com.linkintersystems.myai.port.in.audit;

import java.util.Map;
import java.util.Objects;

public record ExchangeView(String path, Map<String, String> requestHeaders, String requestBody, int status,
        Map<String, String> responseHeaders, String responseBody) {

    public ExchangeView {
        Objects.requireNonNull(path, "path");
        requestHeaders = Map.copyOf(Objects.requireNonNull(requestHeaders, "requestHeaders"));
        Objects.requireNonNull(requestBody, "requestBody");
        responseHeaders = Map.copyOf(Objects.requireNonNull(responseHeaders, "responseHeaders"));
        Objects.requireNonNull(responseBody, "responseBody");
    }
}
