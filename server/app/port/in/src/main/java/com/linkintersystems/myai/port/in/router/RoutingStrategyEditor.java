package com.linkintersystems.myai.port.in.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import java.util.Objects;

public record RoutingStrategyEditor(RoutingStrategyTypeId id, String displayName, boolean active, String settingsHtml) {

    public RoutingStrategyEditor {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(settingsHtml, "settingsHtml");
    }
}
