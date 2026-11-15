package com.linkintersystems.myai.plugins.generic;

import com.linkintersystems.myai.plugin.api.WebInterfaceDefinition;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

final class WebInterfaceLines {

    private static final Pattern NAME = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");
    private static final String SEPARATOR = "\\|";

    private final String text;

    WebInterfaceLines(String text) {
        this.text = Objects.requireNonNull(text, "text");
    }

    List<WebInterfaceDefinition> parse(List<String> errors) {
        List<WebInterfaceDefinition> definitions = new ArrayList<>();
        for (String line : new TextLines(text).lines()) {
            definitionOf(line).ifPresentOrElse(definitions::add,
                    () -> errors.add("Web interfaces: \"" + line + "\" is no name | title | /path | port (the port is optional)"));
        }
        return definitions;
    }

    private Optional<WebInterfaceDefinition> definitionOf(String line) {
        List<String> parts = List.of(line.split(SEPARATOR, -1)).stream().map(String::strip).toList();
        if (parts.size() < 3 || parts.size() > 4 || !NAME.matcher(parts.get(0)).matches() || parts.get(1).isEmpty()
                || !parts.get(2).startsWith("/")) {
            return Optional.empty();
        }
        Optional<Integer> port = parts.size() == 4 ? new PortText(parts.get(3)).port() : Optional.empty();
        if (parts.size() == 4 && port.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new WebInterfaceDefinition(parts.get(0), parts.get(1), parts.get(2), port, true));
    }
}
