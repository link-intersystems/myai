package com.linkintersystems.myai.plugin.api;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public sealed interface RoutingDecision {

    record RouteTo(String service, String model, Optional<Effort> effort) implements RoutingDecision {

        public RouteTo {
            Objects.requireNonNull(service, "service");
            Objects.requireNonNull(model, "model");
            Objects.requireNonNull(effort, "effort");
        }

        public RouteTo(String service, String model) {
            this(service, model, Optional.empty());
        }
    }

    record ForwardUnchanged(String service, Optional<String> replaceModel) implements RoutingDecision {

        public ForwardUnchanged {
            Objects.requireNonNull(service, "service");
            Objects.requireNonNull(replaceModel, "replaceModel");
        }
    }

    record ListModels(List<String> models) implements RoutingDecision {

        public ListModels {
            models = List.copyOf(Objects.requireNonNull(models, "models"));
        }
    }

    record Reject(int status, String reason) implements RoutingDecision {

        public Reject {
            Objects.requireNonNull(reason, "reason");
        }
    }
}
