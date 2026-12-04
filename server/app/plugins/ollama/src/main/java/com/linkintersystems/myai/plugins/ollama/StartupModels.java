package com.linkintersystems.myai.plugins.ollama;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

final class StartupModels {

    private static final String SEPARATOR = ",";

    private final String setting;

    StartupModels(String setting) {
        this.setting = Objects.requireNonNull(setting, "setting");
    }

    List<String> names() {
        return Arrays.stream(setting.split(SEPARATOR)).map(String::strip).filter(name -> !name.isEmpty()).distinct().toList();
    }

    boolean contains(String model) {
        return names().contains(model);
    }

    String with(String model, boolean loadOnStartup) {
        Objects.requireNonNull(model, "model");
        List<String> changed = new ArrayList<>(names());
        changed.remove(model);
        if (loadOnStartup) {
            changed.add(model);
        }
        return String.join(SEPARATOR, changed);
    }
}
