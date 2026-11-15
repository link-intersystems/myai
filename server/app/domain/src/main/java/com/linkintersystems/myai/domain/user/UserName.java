package com.linkintersystems.myai.domain.user;

import java.util.Objects;
import java.util.regex.Pattern;

public record UserName(String value) implements Comparable<UserName> {

    private static final Pattern FORMAT = Pattern.compile("[a-z0-9][a-z0-9._-]{0,31}");

    public UserName {
        Objects.requireNonNull(value, "value");
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("A user name is 1 to 32 lowercase letters, digits, '.', '_' or '-'");
        }
    }

    @Override
    public int compareTo(UserName other) {
        return value.compareTo(other.value);
    }

    @Override
    public String toString() {
        return value;
    }
}
