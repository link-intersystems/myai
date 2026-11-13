package com.linkintersystems.myai.port.in.router;

import java.util.Objects;

public sealed interface StrategyEditOutcome {

    record Saved() implements StrategyEditOutcome {
    }

    record Shown(RoutingStrategyEditor editor) implements StrategyEditOutcome {

        public Shown {
            Objects.requireNonNull(editor, "editor");
        }
    }
}
