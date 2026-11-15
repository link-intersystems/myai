package com.linkintersystems.myai.domain.image;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ImageUpdateCheckTest {

    private static final Instant CHECKED = Instant.parse("2026-11-15T10:00:00Z");
    private static final ImageRepository OLLAMA = new ImageRepository("docker.io", "ollama/ollama");
    private static final ImageUpdateSettings DAILY = ImageUpdateSettings.DEFAULTS;

    private final ImageUpdateCheck check = new ImageUpdateCheck(new LlmServiceId("s1"), OLLAMA, CHECKED,
            List.of(new RegistryTag("0.13.1-rocm", Optional.empty())), Map.of());

    @Test
    void isDueOnceTheIntervalHasPassed() {
        assertThat(check.isDue(OLLAMA, DAILY, CHECKED.plus(Duration.ofHours(23)))).isFalse();
        assertThat(check.isDue(OLLAMA, DAILY, CHECKED.plus(Duration.ofHours(24)))).isTrue();
    }

    @Test
    void isDueAtOnceForAnotherRepository() {
        assertThat(check.isDue(new ImageRepository("ghcr.io", "x/ollama"), DAILY, CHECKED.plusSeconds(60))).isTrue();
    }

    @Test
    void isDueAtOnceWhenTheFeatureWasSwitchedOnAfterTheCheck() {
        ImageUpdateSettings switchedOn = DAILY.changed(false, DAILY.interval(), CHECKED).changed(true, DAILY.interval(), CHECKED.plusSeconds(30));

        assertThat(check.isDue(OLLAMA, switchedOn, CHECKED.plusSeconds(60))).isTrue();
    }

    @Test
    void aFailureKeepsTheTagsAndHoldsBackUntilTheRegistryAllowsRetrying() {
        Instant failedAt = CHECKED.plus(Duration.ofDays(1));
        ImageUpdateCheck limited = check.failed(new ImageUpdateFailure("rate-limited", failedAt, Optional.of(failedAt.plus(Duration.ofHours(30)))));
        ImageUpdateSettings hourly = new ImageUpdateSettings(true, Duration.ofHours(1), Optional.empty());

        assertThat(limited.tags()).isEqualTo(check.tags());
        assertThat(limited.attemptedAt()).isEqualTo(failedAt);
        assertThat(limited.isDue(OLLAMA, hourly, failedAt.plus(Duration.ofHours(29)))).isFalse();
        assertThat(limited.isDue(OLLAMA, hourly, failedAt.plus(Duration.ofHours(30)))).isTrue();
    }
}
