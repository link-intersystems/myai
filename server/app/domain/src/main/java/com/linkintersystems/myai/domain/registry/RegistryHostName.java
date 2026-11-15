package com.linkintersystems.myai.domain.registry;

import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

final class RegistryHostName {

    private static final Pattern SCHEME = Pattern.compile("^https?://");
    private static final Pattern HOST_WITH_OPTIONAL_PORT = Pattern.compile("[a-z0-9]([a-z0-9.-]*[a-z0-9])?(:[0-9]{1,5})?");
    private static final String LEGACY_DOCKER_HUB_INDEX = "index.docker.io/v1";
    private static final Set<String> DOCKER_HUB_NAMES = Set.of("docker.io", "index.docker.io", "registry-1.docker.io", "hub.docker.com",
            LEGACY_DOCKER_HUB_INDEX);

    private final String input;

    RegistryHostName(String input) {
        this.input = Objects.requireNonNull(input, "input");
    }

    String normalized() {
        String name = withoutTrailingSlash(withoutScheme(input.trim().toLowerCase(Locale.ROOT)));
        if (DOCKER_HUB_NAMES.contains(name)) {
            return RegistryHost.DOCKER_HUB;
        }
        if (!HOST_WITH_OPTIONAL_PORT.matcher(name).matches()) {
            throw new IllegalArgumentException("Not a registry host, such as ghcr.io or registry.example.com:5000: " + input);
        }
        return name;
    }

    private String withoutScheme(String name) {
        return SCHEME.matcher(name).replaceFirst("");
    }

    private String withoutTrailingSlash(String name) {
        return name.endsWith("/") ? name.substring(0, name.length() - 1) : name;
    }
}
