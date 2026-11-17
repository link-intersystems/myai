package com.linkintersystems.myai.application.profile;

import java.util.Objects;

record SwitchStep(String description, Runnable action) {

    SwitchStep {
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(action, "action");
    }
}
