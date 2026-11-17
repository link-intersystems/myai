package com.linkintersystems.myai.port.in.profile;

import java.util.List;
import java.util.Objects;

public record LlmProfileChoices(boolean enabled, List<LlmProfileChoice> profiles) {

    public LlmProfileChoices {
        profiles = List.copyOf(Objects.requireNonNull(profiles, "profiles"));
    }

    public boolean noneActive() {
        return profiles.stream().noneMatch(LlmProfileChoice::active);
    }
}
