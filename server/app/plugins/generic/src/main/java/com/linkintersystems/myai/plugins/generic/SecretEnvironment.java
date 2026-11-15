package com.linkintersystems.myai.plugins.generic;

import com.linkintersystems.myai.plugin.api.Secret;
import com.linkintersystems.myai.plugin.api.Settings;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

final class SecretEnvironment {

    private static final String PREFIX = "env:";

    private final Settings settings;

    SecretEnvironment(Settings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    List<String> names() {
        return settings.secrets().keySet().stream().filter(key -> key.startsWith(PREFIX))
                .map(key -> key.substring(PREFIX.length())).sorted().toList();
    }

    Map<String, String> revealed() {
        Map<String, String> variables = new LinkedHashMap<>();
        names().forEach(name -> variables.put(name, settings.secret(PREFIX + name).orElseThrow().reveal()));
        return variables;
    }

    Settings parse(String text, Settings into, List<String> errors) {
        Settings parsed = withoutSecrets(into);
        for (String line : new TextLines(text).lines()) {
            int separator = line.indexOf('=');
            String name = separator < 0 ? line : line.substring(0, separator).strip();
            if (!new EnvironmentVariables("").isName(name)) {
                errors.add("Secret environment: \"" + name + "\" is no variable name");
            } else if (separator < 0) {
                parsed = kept(parsed, name, errors);
            } else if (line.substring(separator + 1).isBlank()) {
                errors.add("Secret environment: " + name + " needs a value");
            } else {
                parsed = parsed.withSecret(PREFIX + name, new Secret(line.substring(separator + 1)));
            }
        }
        return parsed;
    }

    private Settings kept(Settings parsed, String name, List<String> errors) {
        return settings.secret(PREFIX + name).map(stored -> parsed.withSecret(PREFIX + name, stored)).orElseGet(() -> {
            errors.add("Secret environment: " + name + " has no stored value; write " + name + "=value");
            return parsed;
        });
    }

    private Settings withoutSecrets(Settings into) {
        Settings cleared = into;
        for (String name : new SecretEnvironment(into).names()) {
            cleared = cleared.without(PREFIX + name);
        }
        return cleared;
    }
}
