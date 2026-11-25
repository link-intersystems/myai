package com.linkintersystems.myai.application.plugin;

import com.linkintersystems.myai.plugin.api.MyaiPlugin;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

final class PluginKinds {

    private final MyaiPlugin plugin;

    PluginKinds(MyaiPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    Optional<String> problem() {
        List<Class<?>> implemented = implemented();
        if (implemented.size() == 1) {
            return Optional.empty();
        }
        return Optional.of("must implement exactly one of " + names(all()) + ", but implements "
                + (implemented.isEmpty() ? "none" : names(implemented)));
    }

    private List<Class<?>> implemented() {
        return all().stream().filter(kind -> kind.isInstance(plugin)).toList();
    }

    private List<Class<?>> all() {
        return Arrays.asList(MyaiPlugin.class.getPermittedSubclasses());
    }

    private String names(List<Class<?>> kinds) {
        return kinds.stream().map(Class::getSimpleName).collect(Collectors.joining(", "));
    }
}
