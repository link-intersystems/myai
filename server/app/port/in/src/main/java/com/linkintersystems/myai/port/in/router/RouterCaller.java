package com.linkintersystems.myai.port.in.router;

import java.util.Objects;

public record RouterCaller(Kind kind, String name) {

    public static final RouterCaller ANONYMOUS = new RouterCaller(Kind.ANONYMOUS, "anonymous");
    public static final RouterCaller SERVICE = new RouterCaller(Kind.SERVICE, "LLM service");

    public enum Kind {
        USER,
        SERVICE,
        ANONYMOUS
    }

    public RouterCaller {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(name, "name");
    }
}
