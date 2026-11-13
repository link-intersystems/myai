package com.linkintersystems.myai.domain.plugin;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class AutomaticUpdatePolicy {

    private static final String INSTALL_PREFIX = "+";

    private final List<String> entries;

    public AutomaticUpdatePolicy(List<String> entries) {
        this.entries = List.copyOf(Objects.requireNonNull(entries, "entries"));
        rules();
    }

    public Map<PluginId, UpdateRule> rules() {
        Map<PluginId, UpdateRule> rules = new LinkedHashMap<>();
        entries.stream()
                .map(String::strip)
                .filter(entry -> !entry.isEmpty())
                .forEach(entry -> rules.put(pluginOf(entry), ruleOf(entry)));
        return rules;
    }

    private PluginId pluginOf(String entry) {
        return new PluginId(entry.startsWith(INSTALL_PREFIX) ? entry.substring(INSTALL_PREFIX.length()).strip() : entry);
    }

    private UpdateRule ruleOf(String entry) {
        return entry.startsWith(INSTALL_PREFIX) ? UpdateRule.INSTALL_OR_UPDATE : UpdateRule.UPDATE_IF_PRESENT;
    }
}
