package com.linkintersystems.myai.port.in.router;

import com.linkintersystems.myai.domain.routing.EffortOverride;
import com.linkintersystems.myai.domain.routing.RouterApiMode;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import java.util.Objects;

public record RoutingStrategyEditor(RoutingStrategyId id, RoutingStrategyName name, String typeDisplayName, boolean active,
        RouterApiMode apiMode, EffortOverride effort, String settingsHtml) {

    public RoutingStrategyEditor {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(typeDisplayName, "typeDisplayName");
        Objects.requireNonNull(apiMode, "apiMode");
        Objects.requireNonNull(effort, "effort");
        Objects.requireNonNull(settingsHtml, "settingsHtml");
    }
}
