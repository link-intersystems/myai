package com.linkintersystems.myai.plugin.api;

import java.util.Objects;

public sealed interface SubmitResult {

    record Saved(Settings settings) implements SubmitResult {

        public Saved {
            Objects.requireNonNull(settings, "settings");
        }
    }

    record Invalid(Html page) implements SubmitResult {

        public Invalid {
            Objects.requireNonNull(page, "page");
        }
    }

    record Preview(Html page) implements SubmitResult {

        public Preview {
            Objects.requireNonNull(page, "page");
        }
    }
}
