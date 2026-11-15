package com.linkintersystems.myai.domain.user;

import java.util.Objects;

public record PasswordHash(String value) {

    public static final PasswordHash UNSET = new PasswordHash("unset");

    public PasswordHash {
        Objects.requireNonNull(value, "value");
    }

    public boolean isUnset() {
        return equals(UNSET);
    }

    @Override
    public String toString() {
        return "PasswordHash[***]";
    }
}
