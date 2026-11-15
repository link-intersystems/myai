package com.linkintersystems.myai.domain.user;

import java.util.Objects;

public record ApiTokenHash(String value) {

    public ApiTokenHash {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public String toString() {
        return "ApiTokenHash[***]";
    }
}
