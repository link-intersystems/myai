package com.linkintersystems.myai.domain.service;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public record WebInterfaceSelection(Optional<Set<WebInterfaceName>> chosen) {

    public static final WebInterfaceSelection DEFAULTS = new WebInterfaceSelection(Optional.empty());

    public WebInterfaceSelection {
        chosen = Objects.requireNonNull(chosen, "chosen").map(Set::copyOf);
    }

    public WebInterfaceSelection(Set<WebInterfaceName> chosen) {
        this(Optional.of(chosen));
    }

    public boolean exports(WebInterfaceName name, boolean exportedByDefault) {
        Objects.requireNonNull(name, "name");
        return chosen.map(names -> names.contains(name)).orElse(exportedByDefault);
    }
}
