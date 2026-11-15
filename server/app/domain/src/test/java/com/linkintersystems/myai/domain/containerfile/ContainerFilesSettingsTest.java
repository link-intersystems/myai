package com.linkintersystems.myai.domain.containerfile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class ContainerFilesSettingsTest {

    @Test
    void defaultsToEnabledWithFiveSecondsOneGigabyte256KilobytesAndAThousandEntries() {
        ContainerFilesSettings defaults = ContainerFilesSettings.DEFAULTS;

        assertThat(defaults.enabled()).isTrue();
        assertThat(defaults.budget()).isEqualTo(new ReadBudget(Duration.ofSeconds(5), 1024L * 1024 * 1024));
        assertThat(defaults.previewBytes()).isEqualTo(256 * 1024);
        assertThat(defaults.maxEntries()).isEqualTo(1000);
    }

    @Test
    void acceptsTheLimitsOfEachRange() {
        new ReadBudget(Duration.ofSeconds(1), 16L * 1024 * 1024);
        new ReadBudget(Duration.ofSeconds(300), 102_400L * 1024 * 1024);
        new ContainerFilesSettings(true, ContainerFilesSettings.DEFAULTS.budget(), 16 * 1024, 100);
        new ContainerFilesSettings(true, ContainerFilesSettings.DEFAULTS.budget(), 4096 * 1024, 100_000);
    }

    @Test
    void rejectsValuesOutsideTheRanges() {
        ReadBudget budget = ContainerFilesSettings.DEFAULTS.budget();
        assertThatIllegalArgumentException().isThrownBy(() -> new ReadBudget(Duration.ofSeconds(301), budget.bytes()))
                .withMessageContaining("1 to 300 seconds");
        assertThatIllegalArgumentException().isThrownBy(() -> new ReadBudget(budget.time(), 15L * 1024 * 1024))
                .withMessageContaining("16 to 102400 MB");
        assertThatIllegalArgumentException().isThrownBy(() -> new ContainerFilesSettings(true, budget, 8 * 1024, 1000))
                .withMessageContaining("16 to 4096 KB");
        assertThatIllegalArgumentException().isThrownBy(() -> new ContainerFilesSettings(true, budget, 256 * 1024, 99))
                .withMessageContaining("100 to 100000 entries");
    }
}
