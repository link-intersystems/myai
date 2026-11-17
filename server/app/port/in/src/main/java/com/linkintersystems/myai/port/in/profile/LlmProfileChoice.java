package com.linkintersystems.myai.port.in.profile;

import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.profile.LlmProfileName;
import java.util.Objects;

public record LlmProfileChoice(LlmProfileId id, LlmProfileName name, boolean active) {

    public LlmProfileChoice {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
    }
}
