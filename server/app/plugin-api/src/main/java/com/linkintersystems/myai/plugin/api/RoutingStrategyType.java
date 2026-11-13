package com.linkintersystems.myai.plugin.api;

public interface RoutingStrategyType {

    TypeId id();

    String displayName();

    Settings defaultSettings();

    SettingsPage<Settings> settingsPage();

    RoutingStrategy create(Settings settings, RoutingContext context);
}
