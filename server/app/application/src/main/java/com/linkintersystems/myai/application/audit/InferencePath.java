package com.linkintersystems.myai.application.audit;

import java.util.Objects;
import java.util.Set;

final class InferencePath {

    private static final Set<String> PATHS = Set.of("/v1/messages", "/v1/chat/completions", "/v1/responses");

    private final String method;
    private final String path;

    InferencePath(String method, String path) {
        this.method = Objects.requireNonNull(method, "method");
        this.path = Objects.requireNonNull(path, "path");
    }

    boolean matches() {
        return method.equals("POST") && PATHS.contains(normalized());
    }

    private String normalized() {
        String withoutQuery = path.contains("?") ? path.substring(0, path.indexOf('?')) : path;
        return withoutQuery.endsWith("/") && withoutQuery.length() > 1
                ? withoutQuery.substring(0, withoutQuery.length() - 1) : withoutQuery;
    }
}
