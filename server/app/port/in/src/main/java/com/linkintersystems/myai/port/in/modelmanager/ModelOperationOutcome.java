package com.linkintersystems.myai.port.in.modelmanager;

import java.util.List;
import java.util.Objects;

public sealed interface ModelOperationOutcome {

    record Queued(ModelOperationId operation) implements ModelOperationOutcome {

        public Queued {
            Objects.requireNonNull(operation, "operation");
        }
    }

    record Refused(String reason) implements ModelOperationOutcome {

        public Refused {
            Objects.requireNonNull(reason, "reason");
        }
    }

    record NeedsConfirmation(boolean loaded, List<String> routes) implements ModelOperationOutcome {

        public NeedsConfirmation {
            routes = List.copyOf(Objects.requireNonNull(routes, "routes"));
        }
    }
}
