package com.linkintersystems.myai.domain.throughput;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GeneratedTokensTest {

    @Test
    void prefersTheGenerationTimeTheServiceReported() {
        GeneratedTokens tokens = new GeneratedTokens(100, Optional.of(Duration.ofSeconds(2)));

        assertThat(tokens.rate(Duration.ofSeconds(10))).contains(new TokenRate(50));
    }

    @Test
    void fallsBackToTheMeasuredGenerationTime() {
        GeneratedTokens tokens = new GeneratedTokens(100, Optional.empty());

        assertThat(tokens.rate(Duration.ofSeconds(4))).contains(new TokenRate(25));
    }

    @Test
    void hasNoRateWithoutTokensOrTime() {
        assertThat(new GeneratedTokens(0, Optional.empty()).rate(Duration.ofSeconds(1))).isEmpty();
        assertThat(new GeneratedTokens(5, Optional.empty()).rate(Duration.ZERO)).isEmpty();
    }
}
