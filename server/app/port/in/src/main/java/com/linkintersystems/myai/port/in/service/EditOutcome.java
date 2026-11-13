package com.linkintersystems.myai.port.in.service;

import java.util.Objects;

public sealed interface EditOutcome {

    record Saved() implements EditOutcome {
    }

    record Invalid(LlmServiceEditor editor) implements EditOutcome {

        public Invalid {
            Objects.requireNonNull(editor, "editor");
        }
    }
}
