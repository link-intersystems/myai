package com.linkintersystems.myai.plugins.strata;

import java.util.Objects;

final class StrataModelNames {

    private static final String FAMILY_SEPARATOR = "/";

    private final StrataCatalog catalog;

    StrataModelNames(StrataCatalog catalog) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
    }

    String nameOf(StrataTag tag) {
        return catalog.keys().stream().filter(key -> new StrataTag(new StrataModel(key)).equals(tag)).findFirst()
                .orElse(tag.value());
    }

    StrataTag tagOf(String name) {
        return name.contains(FAMILY_SEPARATOR) ? new StrataTag(new StrataModel(name)) : new StrataTag(name);
    }
}
