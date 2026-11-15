package com.linkintersystems.myai.domain.image;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ImageUpdateSettingsTest {

    private static final Instant NOW = Instant.parse("2026-11-15T10:00:00Z");

    @Test
    void isOnAndDailyByDefault() {
        assertThat(ImageUpdateSettings.DEFAULTS.enabled()).isTrue();
        assertThat(ImageUpdateSettings.DEFAULTS.intervalHours()).isEqualTo(24);
    }

    @Test
    void remembersWhenItWasSwitchedOn() {
        ImageUpdateSettings off = ImageUpdateSettings.DEFAULTS.changed(false, Duration.ofHours(24), NOW);
        ImageUpdateSettings on = off.changed(true, Duration.ofHours(24), NOW.plusSeconds(5));

        assertThat(off.switchedOnAt()).isEmpty();
        assertThat(on.switchedOnAt()).contains(NOW.plusSeconds(5));
        assertThat(on.changed(true, Duration.ofHours(6), NOW.plusSeconds(9)).switchedOnAt()).contains(NOW.plusSeconds(5));
    }

    @Test
    void checksEvery1To168Hours() {
        assertThatIllegalArgumentException().isThrownBy(() -> new ImageUpdateSettings(true, Duration.ofMinutes(59), Optional.empty()));
        assertThatIllegalArgumentException().isThrownBy(() -> new ImageUpdateSettings(true, Duration.ofHours(169), Optional.empty()));
    }
}
