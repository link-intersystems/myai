package com.linkintersystems.myai.domain.service;

import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

public record WebInterfaceName(String value) {

    private static final Pattern FORMAT = Pattern.compile("[a-z0-9][a-z0-9-]*");
    private static final Set<String> RESERVED = Set.of("start", "stop", "restart", "delete", "files", "actions", "image-versions",
            "logs", "panel");

    public WebInterfaceName {
        Objects.requireNonNull(value, "value");
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("A web interface name has lowercase letters, digits and -: " + value);
        }
        if (RESERVED.contains(value)) {
            throw new IllegalArgumentException("The web interface name " + value + " is reserved by myai");
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
