package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.plugin.api.RequestKind;

final class RequestKinds {

    RequestKind of(String method, String path) {
        String withoutQuery = path.contains("?") ? path.substring(0, path.indexOf('?')) : path;
        String normalized = withoutQuery.endsWith("/") && withoutQuery.length() > 1
                ? withoutQuery.substring(0, withoutQuery.length() - 1) : withoutQuery;
        return switch (method + " " + normalized) {
            case "POST /v1/messages" -> RequestKind.MESSAGES;
            case "POST /v1/chat/completions" -> RequestKind.CHAT_COMPLETIONS;
            case "GET /v1/models" -> RequestKind.MODELS;
            default -> RequestKind.OTHER;
        };
    }
}
