package com.linkintersystems.myai.port.in.modelmanager;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record ModelOperationView(ModelOperationId id, ModelOperationKind kind, String model, ModelOperationState state,
        Optional<OperationSite> site, Optional<Double> fraction, String text, String detail, String startedBy, List<String> lastLines) {

    public ModelOperationView {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(site, "site");
        Objects.requireNonNull(fraction, "fraction");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(detail, "detail");
        Objects.requireNonNull(startedBy, "startedBy");
        lastLines = List.copyOf(Objects.requireNonNull(lastLines, "lastLines"));
    }
}
