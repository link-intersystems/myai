package com.linkintersystems.myai.plugins.searxngmcp;

import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Settings;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

final class SearxngMcpSettings {

    static final String IMAGE = "image";
    static final String SEARXNG_URL = "searxng-url";

    private static final Pattern IMAGE_FORMAT = Pattern.compile("[a-z0-9][a-z0-9._/:@-]*");
    private static final Pattern URL_FORMAT = Pattern.compile("https?://[^\\s/]+(/\\S*)?");

    private final Settings settings;

    SearxngMcpSettings(Settings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    String image() {
        return settings.get(IMAGE).orElse("");
    }

    Optional<String> customImage() {
        return settings.get(IMAGE).filter(image -> !image.isBlank());
    }

    String searxngUrl() {
        return settings.get(SEARXNG_URL).orElse("");
    }

    Validated parse(FormData form) {
        List<String> errors = new ArrayList<>();
        String image = form.first(IMAGE).orElse("").strip();
        if (!image.isEmpty() && !IMAGE_FORMAT.matcher(image).matches()) {
            errors.add("Image must be a Docker image name or empty");
        }
        String searxngUrl = form.first(SEARXNG_URL).orElse("").strip();
        if (!URL_FORMAT.matcher(searxngUrl).matches()) {
            errors.add("SearXNG address must be an http or https URL");
        }
        return new Validated(settings.with(IMAGE, image).with(SEARXNG_URL, searxngUrl), errors);
    }

    record Validated(Settings settings, List<String> errors) {

        boolean isValid() {
            return errors.isEmpty();
        }
    }
}
