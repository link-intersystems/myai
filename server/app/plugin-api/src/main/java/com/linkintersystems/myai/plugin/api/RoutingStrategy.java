package com.linkintersystems.myai.plugin.api;

public interface RoutingStrategy {

    RoutingDecision decide(InferenceRequest request);
}
