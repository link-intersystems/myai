package com.linkintersystems.myai.domain.audit;

import java.util.Objects;

public record AuditCaller(Kind kind, String name) {

    public enum Kind {
        USER,
        SERVICE,
        ANONYMOUS
    }

    public AuditCaller {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(name, "name");
    }

    public boolean isUser(String userName) {
        return kind == Kind.USER && name.equals(Objects.requireNonNull(userName, "userName"));
    }
}
