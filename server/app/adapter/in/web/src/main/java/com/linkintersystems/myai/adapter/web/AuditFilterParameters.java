package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.audit.AuditSessionFilter;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

record AuditFilterParameters(Optional<String> user, Optional<String> agent, Optional<String> since, Optional<String> days) {

    AuditFilterParameters {
        Objects.requireNonNull(user, "user");
        Objects.requireNonNull(agent, "agent");
        Objects.requireNonNull(since, "since");
        Objects.requireNonNull(days, "days");
    }

    AuditSessionFilter filter() {
        return new AuditSessionFilter(nonBlank(user), nonBlank(agent), nonBlank(since).flatMap(this::day),
                nonBlank(days).flatMap(this::count));
    }

    Map<String, String> values() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("user", user.orElse(""));
        values.put("agent", agent.orElse(""));
        values.put("since", since.orElse(""));
        values.put("days", days.orElse(""));
        return values;
    }

    private Optional<String> nonBlank(Optional<String> value) {
        return value.map(String::strip).filter(text -> !text.isEmpty());
    }

    private Optional<LocalDate> day(String value) {
        try {
            return Optional.of(LocalDate.parse(value));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    private Optional<Integer> count(String value) {
        try {
            return Optional.of(Integer.parseInt(value)).filter(days -> days >= 0);
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
