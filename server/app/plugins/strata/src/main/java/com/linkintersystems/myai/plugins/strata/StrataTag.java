package com.linkintersystems.myai.plugins.strata;

import java.util.Locale;
import java.util.Objects;

record StrataTag(String value) {

    private static final String DEFAULT_FAMILY = "qwen";
    private static final String FAMILY_SEPARATOR = "-";

    StrataTag {
        Objects.requireNonNull(value, "value");
        value = value.toLowerCase(Locale.ROOT);
    }

    StrataTag(StrataModel model) {
        this(model.family().filter(family -> !family.equals(DEFAULT_FAMILY))
                .map(family -> family + FAMILY_SEPARATOR + model.size()).orElse(model.size()));
    }
}
