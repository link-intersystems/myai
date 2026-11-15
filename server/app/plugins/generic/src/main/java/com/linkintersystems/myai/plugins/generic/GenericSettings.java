package com.linkintersystems.myai.plugins.generic;

import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.ContainerVolume;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.WebInterfaceDefinition;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

final class GenericSettings {

    static final String IMAGE = "image";
    static final String ENTRYPOINT = "entrypoint";
    static final String COMMAND = "command";
    static final String ENVIRONMENT = "environment";
    static final String SECRET_ENVIRONMENT = "secret-environment";
    static final String VOLUMES = "volumes";
    static final String PORT = "port";
    static final String APIS = "apis";
    static final String WEB_INTERFACES = "web-interfaces";
    static final String DEFAULT_PORT = "8080";

    private static final String LIST_SEPARATOR = ",";

    private final Settings settings;

    GenericSettings(Settings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    String image() {
        return text(IMAGE);
    }

    List<String> entrypoint() {
        return new TextLines(text(ENTRYPOINT)).lines();
    }

    List<String> command() {
        return new TextLines(text(COMMAND)).lines();
    }

    Map<String, String> environment() {
        return new EnvironmentVariables(text(ENVIRONMENT)).parse(new ArrayList<>());
    }

    SecretEnvironment secretEnvironment() {
        return new SecretEnvironment(settings);
    }

    List<ContainerVolume> volumes() {
        return new Volumes(text(VOLUMES)).parse(new ArrayList<>());
    }

    int port() {
        return new PortText(settings.get(PORT).orElse(DEFAULT_PORT)).port().orElseThrow();
    }

    Set<ApiFlavor> apis() {
        Set<ApiFlavor> apis = EnumSet.noneOf(ApiFlavor.class);
        for (String api : text(APIS).split(LIST_SEPARATOR)) {
            if (!api.isBlank()) {
                apis.add(ApiFlavor.valueOf(api.strip().toUpperCase(Locale.ROOT)));
            }
        }
        return apis;
    }

    List<WebInterfaceDefinition> webInterfaces() {
        return new WebInterfaceLines(text(WEB_INTERFACES)).parse(new ArrayList<>());
    }

    String text(String key) {
        return settings.get(key).orElse("");
    }
}
