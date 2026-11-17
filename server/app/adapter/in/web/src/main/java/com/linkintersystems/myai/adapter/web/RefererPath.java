package com.linkintersystems.myai.adapter.web;

import java.net.URI;
import java.util.Objects;
import java.util.Optional;

record RefererPath(Optional<String> referer) {

    private static final String HOME = "/";

    RefererPath {
        Objects.requireNonNull(referer, "referer");
    }

    String pageOrHome() {
        return referer.flatMap(this::localPathOf).orElse(HOME);
    }

    private Optional<String> localPathOf(String header) {
        try {
            URI uri = URI.create(header);
            return Optional.ofNullable(uri.getRawPath())
                    .filter(path -> path.startsWith("/") && !path.startsWith("//"))
                    .map(path -> uri.getRawQuery() == null ? path : path + "?" + uri.getRawQuery());
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
