package com.linkintersystems.myai.plugin.api;

import java.util.List;
import java.util.Set;

public interface LlmServiceType {

    TypeId id();

    String displayName();

    Settings defaultSettings();

    SettingsPage<LlmServiceConfig> settingsPage();

    List<String> availableModels(LlmServiceConfig config, ServiceConnection connection);

    Set<ApiFlavor> apis();

    default Set<ApiFlavor> apis(LlmServiceConfig config) {
        return apis();
    }
}
