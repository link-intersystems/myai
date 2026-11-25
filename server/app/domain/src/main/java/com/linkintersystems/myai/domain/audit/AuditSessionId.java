package com.linkintersystems.myai.domain.audit;

import java.util.Objects;
import java.util.regex.Pattern;

public record AuditSessionId(String value) {

    private static final Pattern FORMAT = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    public AuditSessionId {
        Objects.requireNonNull(value, "value");
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid audit session id: " + value);
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
