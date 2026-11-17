package com.linkintersystems.myai.application.profile;

import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.port.in.router.ActivateRoutingStrategyPort;
import java.util.Objects;

public final class GuardedActivateRoutingStrategyPortImplementor implements ActivateRoutingStrategyPort {

    private final ActivateRoutingStrategyPort activation;
    private final ActiveLlmProfileGuard guard;

    public GuardedActivateRoutingStrategyPortImplementor(ActivateRoutingStrategyPort activation, ActiveLlmProfileGuard guard) {
        this.activation = Objects.requireNonNull(activation, "activation");
        this.guard = Objects.requireNonNull(guard, "guard");
    }

    @Override
    public void activate(RoutingStrategyId strategy) {
        guard.manualChange(() -> activation.activate(strategy));
    }

    @Override
    public void deactivate() {
        guard.manualChange(activation::deactivate);
    }
}
