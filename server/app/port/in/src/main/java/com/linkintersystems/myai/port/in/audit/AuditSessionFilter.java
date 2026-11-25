package com.linkintersystems.myai.port.in.audit;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

public record AuditSessionFilter(Optional<String> user, Optional<String> agent, Optional<LocalDate> since,
        Optional<Integer> inactiveDays) {

    public static final AuditSessionFilter NONE = new AuditSessionFilter(Optional.empty(), Optional.empty(), Optional.empty(),
            Optional.empty());

    public AuditSessionFilter {
        Objects.requireNonNull(user, "user");
        Objects.requireNonNull(agent, "agent");
        Objects.requireNonNull(since, "since");
        Objects.requireNonNull(inactiveDays, "inactiveDays");
        if (inactiveDays.filter(days -> days < 0).isPresent()) {
            throw new IllegalArgumentException("The number of days must not be negative: " + inactiveDays.get());
        }
    }

    public String description() {
        StringBuilder description = new StringBuilder();
        user.ifPresent(value -> description.append(" of user ").append(value));
        agent.ifPresent(value -> description.append(" of agent ").append(value));
        since.ifPresent(value -> description.append(" active since ").append(value));
        inactiveDays.ifPresent(value -> description.append(" last active more than ").append(value).append(" days ago"));
        return description.isEmpty() ? " (all)" : description.toString();
    }
}
