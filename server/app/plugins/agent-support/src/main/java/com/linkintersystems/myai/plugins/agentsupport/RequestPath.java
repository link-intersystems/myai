package com.linkintersystems.myai.plugins.agentsupport;

import java.util.Objects;

final class RequestPath {

    private final String path;

    RequestPath(String path) {
        this.path = Objects.requireNonNull(path, "path");
    }

    boolean is(String expected) {
        return normalized().equals(expected);
    }

    private String normalized() {
        String withoutQuery = path.contains("?") ? path.substring(0, path.indexOf('?')) : path;
        return withoutQuery.endsWith("/") && withoutQuery.length() > 1
                ? withoutQuery.substring(0, withoutQuery.length() - 1) : withoutQuery;
    }
}
