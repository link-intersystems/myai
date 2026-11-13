package com.linkintersystems.myai.plugin.api;

public interface LlmServiceType {

    TypeId id();

    String displayName();

    Settings defaultSettings();

    SettingsPage<LlmServiceConfig> settingsPage();
}
