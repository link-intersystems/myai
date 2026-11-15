package com.linkintersystems.myai.port.in.user;

import java.util.Objects;

public record UserSummary(String name, boolean admin, boolean active, boolean hasApiToken, boolean hasPassword) {

    public UserSummary {
        Objects.requireNonNull(name, "name");
    }
}
