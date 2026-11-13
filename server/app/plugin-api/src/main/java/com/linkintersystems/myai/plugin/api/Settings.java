package com.linkintersystems.myai.plugin.api;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class Settings {

    public static final Settings EMPTY = new Settings(Map.of(), Map.of());

    private final Map<String, String> values;
    private final Map<String, Secret> secrets;

    public Settings(Map<String, String> values, Map<String, Secret> secrets) {
        this.values = Map.copyOf(Objects.requireNonNull(values, "values"));
        this.secrets = Map.copyOf(Objects.requireNonNull(secrets, "secrets"));
    }

    public Optional<String> get(String key) {
        return Optional.ofNullable(values.get(key));
    }

    public Optional<Secret> secret(String key) {
        return Optional.ofNullable(secrets.get(key));
    }

    public Settings with(String key, String value) {
        Map<String, String> changed = new LinkedHashMap<>(values);
        changed.put(Objects.requireNonNull(key, "key"), Objects.requireNonNull(value, "value"));
        return new Settings(changed, secrets);
    }

    public Settings without(String key) {
        Map<String, String> changed = new LinkedHashMap<>(values);
        changed.remove(key);
        Map<String, Secret> changedSecrets = new LinkedHashMap<>(secrets);
        changedSecrets.remove(key);
        return new Settings(changed, changedSecrets);
    }

    public Settings withSecret(String key, Secret secret) {
        Map<String, Secret> changed = new LinkedHashMap<>(secrets);
        changed.put(Objects.requireNonNull(key, "key"), Objects.requireNonNull(secret, "secret"));
        return new Settings(values, changed);
    }

    public Map<String, String> values() {
        return values;
    }

    public Map<String, Secret> secrets() {
        return secrets;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Settings settings && values.equals(settings.values) && secrets.equals(settings.secrets);
    }

    @Override
    public int hashCode() {
        return Objects.hash(values, secrets);
    }

    @Override
    public String toString() {
        return "Settings" + values + " secrets " + secrets.keySet();
    }
}
