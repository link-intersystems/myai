package com.linkintersystems.myai.port.in.image;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public record ImageUpdateProblem(LlmServiceId service, LlmServiceName name, String reason, Instant at, Optional<Instant> retryAt,
        boolean credentialRejected) {

    public ImageUpdateProblem {
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(retryAt, "retryAt");
    }
}
