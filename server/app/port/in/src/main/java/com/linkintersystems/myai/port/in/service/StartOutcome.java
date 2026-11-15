package com.linkintersystems.myai.port.in.service;

import java.util.List;
import java.util.Objects;

public sealed interface StartOutcome {

    record Started() implements StartOutcome {
    }

    record UrlNameConflict(List<ConflictingService> running) implements StartOutcome {

        public UrlNameConflict {
            running = List.copyOf(Objects.requireNonNull(running, "running"));
        }
    }

    record DeviceConflict(List<ConflictingService> running) implements StartOutcome {

        public DeviceConflict {
            running = List.copyOf(Objects.requireNonNull(running, "running"));
        }
    }
}
