package com.linkintersystems.myai.port.in.audit;

import java.util.Objects;

public record PartView(Kind kind, String title, String content) {

    public enum Kind {
        TEXT,
        TOOL_CALL,
        TOOL_RESULT,
        TOOL_ERROR,
        OTHER
    }

    public PartView {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(content, "content");
    }

    public boolean folded() {
        return kind != Kind.TEXT;
    }
}
