package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.plugin.api.InferenceRequest;
import com.linkintersystems.myai.plugin.api.RoutingContext;
import com.linkintersystems.myai.plugin.api.RoutingDecision;
import com.linkintersystems.myai.plugin.api.RoutingStrategy;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.TypeId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

final class FakeRoutingStrategyType implements RoutingStrategyType {

    private final List<InferenceRequest> requests = new ArrayList<>();
    private final List<RoutingContext> contexts = new ArrayList<>();
    private Function<InferenceRequest, RoutingDecision> decisions = request -> new RoutingDecision.Reject(400, "no decision");

    @Override
    public TypeId id() {
        return new TypeId("fake-routing");
    }

    @Override
    public String displayName() {
        return "Fake routing";
    }

    @Override
    public Settings defaultSettings() {
        return new Settings(Map.of("level", "1"), Map.of());
    }

    @Override
    public RoutingStrategy create(Settings settings, RoutingContext context) {
        contexts.add(context);
        return request -> {
            requests.add(request);
            return decisions.apply(request);
        };
    }

    void decide(Function<InferenceRequest, RoutingDecision> decisions) {
        this.decisions = decisions;
    }

    List<InferenceRequest> requests() {
        return requests;
    }

    RoutingContext lastContext() {
        return contexts.getLast();
    }
}
