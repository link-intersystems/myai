package com.linkintersystems.myai.adapter.registry;

import java.time.Clock;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Objects;
import java.util.Optional;

record RetryAfter(Optional<String> header) {

    RetryAfter {
        Objects.requireNonNull(header, "header");
    }

    Optional<Instant> retryAt(Clock clock) {
        return header.map(String::strip).flatMap(value -> afterSeconds(value, clock).or(() -> atDate(value)));
    }

    private Optional<Instant> afterSeconds(String value, Clock clock) {
        if (!value.matches("\\d{1,9}")) {
            return Optional.empty();
        }
        return Optional.of(clock.instant().plusSeconds(Long.parseLong(value)));
    }

    private Optional<Instant> atDate(String value) {
        try {
            return Optional.of(ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant());
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }
}
