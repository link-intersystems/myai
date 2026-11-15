package com.linkintersystems.myai.plugin.api;

import java.util.Objects;

public sealed interface ImageTag {

    String name();

    record Versioned(String name, String variant, ImageVersion version) implements ImageTag {

        public Versioned {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(variant, "variant");
            Objects.requireNonNull(version, "version");
        }
    }

    record Floating(String name) implements ImageTag {

        public Floating {
            Objects.requireNonNull(name, "name");
        }
    }
}
