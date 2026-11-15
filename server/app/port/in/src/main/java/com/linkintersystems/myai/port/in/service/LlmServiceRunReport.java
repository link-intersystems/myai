package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.List;
import java.util.Objects;

public record LlmServiceRunReport(List<LlmServiceId> succeeded, List<LlmServiceRunFailure> failed) {

    public LlmServiceRunReport {
        succeeded = List.copyOf(Objects.requireNonNull(succeeded, "succeeded"));
        failed = List.copyOf(Objects.requireNonNull(failed, "failed"));
    }
}
