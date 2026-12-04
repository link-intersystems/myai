package com.linkintersystems.myai.domain.throughput;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

public record GeneratedTokens(long count, Optional<Duration> reportedGenerationTime) {

    private static final double NANOS_PER_SECOND = 1_000_000_000.0;

    public GeneratedTokens {
        if (count < 0) {
            throw new IllegalArgumentException("A token count cannot be negative: " + count);
        }
        Objects.requireNonNull(reportedGenerationTime, "reportedGenerationTime");
    }

    public Optional<TokenRate> rate(Duration measuredGenerationTime) {
        Objects.requireNonNull(measuredGenerationTime, "measuredGenerationTime");
        Duration generationTime = reportedGenerationTime.orElse(measuredGenerationTime);
        if (count == 0 || generationTime.isNegative() || generationTime.isZero()) {
            return Optional.empty();
        }
        return Optional.of(new TokenRate(count * NANOS_PER_SECOND / generationTime.toNanos()));
    }
}
