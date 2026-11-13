package com.linkintersystems.myai.plugin.api;

public interface RoutingStrategyType {

    TypeId id();

    String displayName();

    Settings defaultSettings();

    RoutingStrategy create(Settings settings, RoutingContext context);
}
