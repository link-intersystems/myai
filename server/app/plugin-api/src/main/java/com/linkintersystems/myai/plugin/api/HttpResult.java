package com.linkintersystems.myai.plugin.api;

import java.util.Objects;

public record HttpResult(int status, String body) {

    public HttpResult {
        Objects.requireNonNull(body, "body");
    }

    public boolean isSuccess() {
        return status >= 200 && status < 300;
    }
}
