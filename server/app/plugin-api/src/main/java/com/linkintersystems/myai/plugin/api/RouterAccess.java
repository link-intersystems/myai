package com.linkintersystems.myai.plugin.api;

import java.util.Objects;

public record RouterAccess(String baseUrl, Secret token) {

    public RouterAccess {
        Objects.requireNonNull(baseUrl, "baseUrl");
        Objects.requireNonNull(token, "token");
    }
}
