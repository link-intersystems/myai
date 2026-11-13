package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import java.util.Objects;

public record LlmServiceTypeView(LlmServiceTypeId id, String displayName) {

    public LlmServiceTypeView {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayName, "displayName");
    }
}
