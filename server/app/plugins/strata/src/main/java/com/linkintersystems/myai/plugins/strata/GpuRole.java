package com.linkintersystems.myai.plugins.strata;

import com.linkintersystems.myai.plugin.api.LlmDevice;
import java.util.Objects;

public record GpuRole(LlmDevice gpu, int card, String role) {

    public GpuRole {
        Objects.requireNonNull(gpu, "gpu");
        Objects.requireNonNull(role, "role");
    }

    public String field() {
        return StrataSettings.ROLE_PREFIX + gpu.id();
    }
}
