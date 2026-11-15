package com.linkintersystems.myai.adapter.docker;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

final class PullRefusal {

    private static final List<String> REFUSAL_WORDS = List.of("unauthorized", "denied", "authentication required",
            "no basic auth credentials", "may require 'docker login'");

    private final Throwable failure;

    PullRefusal(Throwable failure) {
        this.failure = Objects.requireNonNull(failure, "failure");
    }

    boolean isRefusal() {
        String message = String.valueOf(failure.getMessage()).toLowerCase(Locale.ROOT);
        return REFUSAL_WORDS.stream().anyMatch(message::contains);
    }
}
