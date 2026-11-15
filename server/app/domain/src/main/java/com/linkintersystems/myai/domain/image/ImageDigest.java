package com.linkintersystems.myai.domain.image;

import java.util.Objects;
import java.util.regex.Pattern;

public record ImageDigest(String value) {

    private static final Pattern FORMAT = Pattern.compile("[a-z0-9]+(?:[.+_-][a-z0-9]+)*:[a-zA-Z0-9=_-]+");

    public ImageDigest {
        Objects.requireNonNull(value, "value");
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid image digest: " + value);
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
