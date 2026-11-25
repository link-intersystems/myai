package com.linkintersystems.myai.domain.audit;

import java.util.Map;
import java.util.Objects;

public record RecordedExchange(String path, Map<String, String> requestHeaders, byte[] requestBody, int status,
        Map<String, String> responseHeaders, byte[] responseBody) {

    public RecordedExchange {
        Objects.requireNonNull(path, "path");
        requestHeaders = Map.copyOf(Objects.requireNonNull(requestHeaders, "requestHeaders"));
        requestBody = Objects.requireNonNull(requestBody, "requestBody").clone();
        responseHeaders = Map.copyOf(Objects.requireNonNull(responseHeaders, "responseHeaders"));
        responseBody = Objects.requireNonNull(responseBody, "responseBody").clone();
    }

    @Override
    public byte[] requestBody() {
        return requestBody.clone();
    }

    @Override
    public byte[] responseBody() {
        return responseBody.clone();
    }
}
