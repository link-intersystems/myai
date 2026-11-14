package com.linkintersystems.myai.plugins.searxng;

import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Secret;
import com.linkintersystems.myai.plugin.api.Settings;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

final class SearxngSettings {

    static final String IMAGE = "image";
    static final String CONFIG_PATH = "config-path";
    static final String WEB_INTERFACE = "web-interface";
    static final String SECRET_KEY = "secret-key";

    private static final Pattern IMAGE_FORMAT = Pattern.compile("[a-z0-9][a-z0-9._/:@-]*");

    private final Settings settings;

    SearxngSettings(Settings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    String image() {
        return settings.get(IMAGE).orElse("");
    }

    Optional<String> configPath() {
        return settings.get(CONFIG_PATH).filter(path -> !path.isBlank());
    }

    boolean webInterface() {
        return !settings.get(WEB_INTERFACE).orElse("true").equals("false");
    }

    Optional<Secret> secretKey() {
        return settings.secret(SECRET_KEY);
    }

    Validated parse(FormData form) {
        List<String> errors = new ArrayList<>();
        String image = form.first(IMAGE).orElse("").strip();
        if (!IMAGE_FORMAT.matcher(image).matches()) {
            errors.add("Image must be a Docker image name");
        }
        String configPath = form.first(CONFIG_PATH).orElse("").strip();
        if (!configPath.isEmpty() && (!configPath.startsWith("/") || configPath.contains(".."))) {
            errors.add("Settings host path must be empty or an absolute host path");
        }
        Settings parsed = settings.with(IMAGE, image).with(CONFIG_PATH, configPath)
                .with(WEB_INTERFACE, String.valueOf(form.first(WEB_INTERFACE).isPresent()));
        return new Validated(parsed, errors);
    }

    record Validated(Settings settings, List<String> errors) {

        boolean isValid() {
            return errors.isEmpty();
        }
    }
}
