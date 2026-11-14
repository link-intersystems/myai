package com.linkintersystems.myai.port.in.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import java.util.Objects;

public record RoutingStrategyEditor(RoutingStrategyId id, RoutingStrategyName name, String typeDisplayName, boolean active,
        String settingsHtml) {

    public RoutingStrategyEditor {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(typeDisplayName, "typeDisplayName");
        Objects.requireNonNull(settingsHtml, "settingsHtml");
    }
}
