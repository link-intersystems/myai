package com.linkintersystems.myai.plugin.api;

import java.util.List;

public interface LlmServiceType {

    TypeId id();

    String displayName();

    Settings defaultSettings();

    SettingsPage<LlmServiceConfig> settingsPage();

    List<String> availableModels(LlmServiceConfig config, ServiceConnection connection);
}
