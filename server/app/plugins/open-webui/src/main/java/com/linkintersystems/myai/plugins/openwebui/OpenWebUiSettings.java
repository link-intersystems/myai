package com.linkintersystems.myai.plugins.openwebui;

import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Secret;
import com.linkintersystems.myai.plugin.api.Settings;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

final class OpenWebUiSettings {

    static final String IMAGE = "image";
    static final String DATA_PATH = "data-path";
    static final String WEB_INTERFACE = "web-interface";
    static final String ROUTER_TOKEN = "router-token";
    static final String SECRET_KEY = "secret-key";

    private static final Pattern IMAGE_FORMAT = Pattern.compile("[a-z0-9][a-z0-9._/:@-]*");

    private final Settings settings;

    OpenWebUiSettings(Settings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    String image() {
        return settings.get(IMAGE).orElse("");
    }

    Optional<String> dataPath() {
        return settings.get(DATA_PATH).filter(path -> !path.isBlank());
    }

    boolean webInterface() {
        return !settings.get(WEB_INTERFACE).orElse("true").equals("false");
    }

    Optional<Secret> routerToken() {
        return settings.secret(ROUTER_TOKEN);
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
        String dataPath = form.first(DATA_PATH).orElse("").strip();
        if (!dataPath.isEmpty() && (!dataPath.startsWith("/") || dataPath.contains(".."))) {
            errors.add("Data path must be empty or an absolute host path");
        }
        Settings parsed = settings.with(IMAGE, image).with(DATA_PATH, dataPath)
                .with(WEB_INTERFACE, String.valueOf(form.first(WEB_INTERFACE).isPresent()));
        if (form.first("remove-router-token").isPresent()) {
            parsed = parsed.without(ROUTER_TOKEN);
        }
        String token = form.first(ROUTER_TOKEN).orElse("").strip();
        return new Validated(token.isEmpty() ? parsed : parsed.withSecret(ROUTER_TOKEN, new Secret(token)), errors);
    }

    record Validated(Settings settings, List<String> errors) {

        boolean isValid() {
            return errors.isEmpty();
        }
    }
}
